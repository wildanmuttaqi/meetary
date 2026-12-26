package com.atol.meetary.data.repository

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import com.atol.meetary.data.backup.EncryptedBackupManager
import com.atol.meetary.data.documents.DocumentReader
import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.ApiKeyVault
import com.atol.meetary.data.local.AudioChunkEntity
import com.atol.meetary.data.local.ChunkStatus
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.DocumentBreakdownStatus
import com.atol.meetary.data.local.MeetingBookmarkEntity
import com.atol.meetary.data.local.MeetingDao
import com.atol.meetary.data.local.MeetingEntity
import com.atol.meetary.data.local.MeetingListItem
import com.atol.meetary.data.local.MeetingPhotoEntity
import com.atol.meetary.data.local.MeetingQaEntity
import com.atol.meetary.data.local.MeetingStatus
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.data.local.OpenActionTaskItem
import com.atol.meetary.data.local.ProjectEntity
import com.atol.meetary.data.local.ProjectListItem
import com.atol.meetary.data.local.SettingsStore
import com.atol.meetary.data.local.TokenOperation
import com.atol.meetary.data.local.TokenUsageAggregate
import com.atol.meetary.data.local.TokenUsageEntity
import com.atol.meetary.data.remote.ChunkExtractionPayload
import com.atol.meetary.data.remote.ConnectionCheckResult
import com.atol.meetary.data.remote.GeminiApiClient
import com.atol.meetary.data.remote.GeminiApiException
import com.atol.meetary.data.remote.GeminiModelCatalog
import com.atol.meetary.data.remote.GeminiModelOption
import com.atol.meetary.data.remote.GeminiPrompts
import com.atol.meetary.data.remote.TokenUsageReport
import com.atol.meetary.export.EditorialExporter
import com.atol.meetary.export.ExportedPdfResult
import com.atol.meetary.media.PhotoWatermarkManager
import com.atol.meetary.recording.AudioImportChunker
import com.atol.meetary.worker.ActionReminderScheduler
import com.atol.meetary.worker.ChunkSyncWorker
import com.atol.meetary.worker.ProcessingNotificationCenter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar
import java.util.UUID

class MeetingRepository(
    private val context: Context,
    private val dao: MeetingDao,
    private val apiKeyVault: ApiKeyVault,
    private val settingsStore: SettingsStore,
    private val geminiApiClient: GeminiApiClient,
    private val audioImportChunker: AudioImportChunker,
    private val documentReader: DocumentReader,
    private val processingCenter: ProcessingNotificationCenter
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val processingMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    fun observeMeetings(): Flow<List<MeetingListItem>> = dao.observeMeetingList()

    fun observeMeetingsForProject(projectId: String): Flow<List<MeetingListItem>> =
        dao.observeMeetingsForProject(projectId)

    fun observeProjects(): Flow<List<ProjectListItem>> = dao.observeProjects()

    fun observeProject(projectId: String): Flow<ProjectEntity?> = dao.observeProject(projectId)

    fun observeAllDocumentBreakdowns(): Flow<List<DocumentBreakdownEntity>> =
        dao.observeAllDocumentBreakdowns()

    fun observeDocumentBreakdownsForProject(projectId: String): Flow<List<DocumentBreakdownEntity>> =
        dao.observeDocumentBreakdownsForProject(projectId)

    fun observeDocumentBreakdown(docId: String): Flow<DocumentBreakdownEntity?> =
        dao.observeDocumentBreakdown(docId)

    suspend fun getMeetingDetails(meetingId: String): MeetingWithDetails? =
        dao.getMeetingDetails(meetingId)

    suspend fun getDocumentBreakdown(docId: String): DocumentBreakdownEntity? =
        dao.getDocumentBreakdown(docId)

    suspend fun createProject(name: String, description: String): ProjectEntity {
        val now = System.currentTimeMillis()
        val project = ProjectEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            description = description.trim(),
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.insertProject(project)
        return project
    }

    suspend fun updateProject(projectId: String, name: String, description: String) {
        val existing = dao.getProject(projectId) ?: return
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return
        dao.updateProject(
            existing.copy(
                name = cleaned,
                description = description.trim(),
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteProject(projectId: String) {
        dao.deleteProjectKeepingItems(projectId)
    }

    suspend fun deleteProjects(projectIds: Collection<String>) {
        projectIds.forEach { id ->
            dao.deleteProjectKeepingItems(id)
        }
    }

    suspend fun assignMeetingToProject(meetingId: String, projectId: String?) {
        val project = projectId?.let { dao.getProject(it) }
        dao.updateMeetingProjectId(meetingId, project?.id, System.currentTimeMillis())
        if (project != null) {
            dao.updateMeetingProjectTag(meetingId, project.name, System.currentTimeMillis())
        }
    }

    suspend fun assignDocumentToProject(docId: String, projectId: String?) {
        val existing = dao.getDocumentBreakdown(docId) ?: return
        dao.updateDocumentBreakdown(
            existing.copy(
                projectId = projectId,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun breakdownDocumentFromUri(uri: Uri, projectId: String? = null): String {
        val loaded = documentReader.readFromUri(uri)
        return createAndAnalyzeDocumentBreakdown(
            projectId = projectId,
            titleHint = loaded.suggestedTitle,
            sourceFileName = loaded.fileName,
            sourceMimeType = loaded.mimeType,
            textContent = loaded.textContent,
            pdfBytes = loaded.pdfBytes,
            rawBytesToStore = loaded.rawBytes
        )
    }

    suspend fun breakdownPastedDocument(
        titleHint: String,
        rawText: String,
        projectId: String? = null
    ): String {
        val cleanedText = rawText.trim()
        require(cleanedText.isNotEmpty()) { "Document text is empty" }
        val resolvedTitle = titleHint.trim().ifEmpty { "Dokumen SOP" }
        val slug = resolvedTitle.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "dokumen" }
            .take(48)
        return createAndAnalyzeDocumentBreakdown(
            projectId = projectId,
            titleHint = resolvedTitle,
            sourceFileName = "$slug.txt",
            sourceMimeType = "text/plain",
            textContent = cleanedText,
            pdfBytes = null,
            rawBytesToStore = cleanedText.toByteArray(Charsets.UTF_8)
        )
    }

    private suspend fun createAndAnalyzeDocumentBreakdown(
        projectId: String?,
        titleHint: String,
        sourceFileName: String,
        sourceMimeType: String,
        textContent: String,
        pdfBytes: ByteArray?,
        rawBytesToStore: ByteArray
    ): String {
        val now = System.currentTimeMillis()
        val settings = settingsStore.getCurrentSettings()
        val docId = UUID.randomUUID().toString()
        val savedPath = if (rawBytesToStore.isNotEmpty()) {
            runCatching {
                documentReader.saveSourceCopy(docId, sourceFileName, rawBytesToStore).absolutePath
            }.getOrDefault("")
        } else {
            ""
        }
        val initial = DocumentBreakdownEntity(
            id = docId,
            projectId = projectId,
            title = titleHint,
            sourceFileName = sourceFileName,
            sourceMimeType = sourceMimeType,
            sourceFilePath = savedPath,
            sourceTextExcerpt = textContent.take(3000),
            status = DocumentBreakdownStatus.ANALYZING,
            modelUsed = settings.modelId,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.insertDocumentBreakdown(initial)

        repoScope.launch {
            runDocumentAnalysis(docId, titleHint, textContent, pdfBytes)
        }
        return docId
    }

    suspend fun retryDocumentBreakdown(docId: String) {
        val doc = dao.getDocumentBreakdown(docId) ?: return
        val storedFile = doc.sourceFilePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
        val storedPdfBytes = if (storedFile != null && doc.sourceMimeType.equals("application/pdf", ignoreCase = true)) {
            runCatching { storedFile.readBytes() }.getOrNull()
        } else {
            null
        }
        val textToAnalyze = if (storedPdfBytes != null) {
            ""
        } else if (storedFile != null && doc.sourceMimeType.startsWith("text/")) {
            runCatching { storedFile.readText(Charsets.UTF_8) }.getOrDefault(doc.sourceTextExcerpt)
        } else {
            doc.sourceTextExcerpt
        }

        if (storedPdfBytes == null && textToAnalyze.isBlank()) {
            dao.updateDocumentBreakdown(
                doc.copy(
                    status = DocumentBreakdownStatus.FAILED,
                    errorMessage = "Please re-import the PDF file to retry analysis.",
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            return
        }
        dao.updateDocumentBreakdown(
            doc.copy(
                status = DocumentBreakdownStatus.ANALYZING,
                errorMessage = null,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        repoScope.launch {
            runDocumentAnalysis(docId, doc.title, textToAnalyze, storedPdfBytes)
        }
    }

    suspend fun resolveOpenableSourceDocument(docId: String): Pair<Uri, String> {
        val doc = dao.getDocumentBreakdown(docId) ?: error("Document not found")
        val stored = doc.sourceFilePath.takeIf { it.isNotBlank() }?.let { File(it) }
        if (stored != null && stored.exists() && stored.length() > 0L) {
            val mime = doc.sourceMimeType.ifBlank { resolveMimeFromName(stored.name) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", stored)
            return uri to mime
        }
        if (doc.sourceTextExcerpt.isNotBlank()) {
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = DocumentReader.sanitizeFileName(
                doc.sourceFileName.ifBlank { "${doc.title}.txt" }.let {
                    if (it.endsWith(".txt", ignoreCase = true) || it.endsWith(".md", ignoreCase = true)) it else "$it.txt"
                }
            )
            val fallbackFile = File(exportsDir, safeName)
            fallbackFile.writeText(doc.sourceTextExcerpt, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fallbackFile)
            return uri to "text/plain"
        }
        error("File asli belum tersimpan untuk dokumen versi lama ini. Unggah ulang file untuk membukanya langsung.")
    }

    private fun resolveMimeFromName(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "md", "markdown" -> "text/markdown"
        else -> "text/plain"
    }

    private suspend fun runDocumentAnalysis(
        docId: String,
        titleHint: String,
        textContent: String,
        pdfBytes: ByteArray?
    ) {
        val existing = dao.getDocumentBreakdown(docId) ?: return
        val taskId = "doc_$docId"
        processingCenter.startOrUpdateTask(
            id = taskId,
            title = "Sedang membuat mind map & SOP...",
            detail = "$titleHint · Menganalisis dokumen dengan Gemini",
            indeterminate = true
        )

        val apiKey = apiKeyVault.getApiKey()
        if (apiKey.isBlank()) {
            val errMsg = "Google AI Studio API key is not set."
            dao.updateDocumentBreakdown(
                existing.copy(
                    status = DocumentBreakdownStatus.FAILED,
                    errorMessage = errMsg,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            processingCenter.finishTaskFailure(taskId, "Gagal membuat mind map", "$titleHint · $errMsg")
            return
        }
        val settings = settingsStore.getCurrentSettings()
        val prompt = GeminiPrompts.buildDocumentBreakdownPrompt(
            titleHint = titleHint,
            documentText = textContent,
            summaryLanguage = settings.summaryLanguage,
            appLanguage = settings.appLanguage,
            glossaryTerms = settings.glossaryTerms
        )

        runCatching {
            val call = executeWithRateLimitRetry(
                onRateLimitWait = { waitMs ->
                    val waitSec = (waitMs / 1000L).coerceAtLeast(1L)
                    processingCenter.startOrUpdateTask(
                        id = taskId,
                        title = "Menunggu batas kuota Gemini...",
                        detail = "$titleHint · Melanjutkan mind map dalam $waitSec dtk",
                        indeterminate = true
                    )
                }
            ) {
                geminiApiClient.analyzeDocumentBreakdown(
                    apiKey = apiKey,
                    modelId = settings.modelId,
                    prompt = prompt,
                    fallbackTitle = titleHint,
                    pdfBytes = pdfBytes,
                    systemInstruction = GeminiPrompts.resolveBaseSystemPrompt(settings.customBasePrompt)
                )
            }
            recordTokenUsage(null, settings.modelId, TokenOperation.DOCUMENT, call.usage)
            val result = call.value
            val resolvedTitle = result.suggestedTitle.ifBlank { titleHint }
            dao.updateDocumentBreakdown(
                existing.copy(
                    title = resolvedTitle,
                    documentSummary = result.documentSummary.trim(),
                    processSteps = result.processSteps.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                    workflowMermaid = result.workflowMermaid.trim(),
                    brainstormPrompts = result.brainstormPrompts.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                    brainstormItems = result.brainstormItems.map { item ->
                        item.copy(question = stripLeadingListMarker(item.question))
                    },
                    mindMapRoot = result.mindMapRoot,
                    status = DocumentBreakdownStatus.COMPLETED,
                    errorMessage = null,
                    modelUsed = settings.modelId,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            processingCenter.finishTaskSuccess(
                id = taskId,
                resultTitle = "Mind map & SOP selesai",
                resultDetail = "$resolvedTitle · ${result.mindMapRoot.children.size} cabang utama siap dibuka"
            )
        }.onFailure { err ->
            val errMsg = diagnoseGeminiError(err, settings.modelId)
            dao.updateDocumentBreakdown(
                existing.copy(
                    status = DocumentBreakdownStatus.FAILED,
                    errorMessage = errMsg,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            processingCenter.finishTaskFailure(
                id = taskId,
                resultTitle = "Gagal membuat mind map",
                errorDetail = "$titleHint · $errMsg"
            )
        }
    }

    suspend fun addMindMapChildNode(
        docId: String,
        parentNodeId: String,
        label: String,
        note: String,
        category: String = "idea"
    ) {
        val cleaned = label.trim()
        if (cleaned.isEmpty()) return
        val doc = dao.getDocumentBreakdown(docId) ?: return
        val newChild = MindMapNode(
            id = "u_${UUID.randomUUID().toString().take(8)}",
            label = cleaned,
            note = note.trim(),
            category = category
        )
        val updatedRoot = appendChildToNode(doc.mindMapRoot, parentNodeId, newChild)
        dao.updateDocumentBreakdown(
            doc.copy(
                mindMapRoot = updatedRoot,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteMindMapNode(docId: String, nodeId: String): Boolean {
        val doc = dao.getDocumentBreakdown(docId) ?: return false
        if (doc.mindMapRoot.id == nodeId) return false
        val (updatedRoot, removed) = removeNodeFromTree(doc.mindMapRoot, nodeId)
        if (!removed) return false
        dao.updateDocumentBreakdown(
            doc.copy(
                mindMapRoot = updatedRoot,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun deleteBrainstormItem(docId: String, index: Int): Boolean {
        val doc = dao.getDocumentBreakdown(docId) ?: return false
        val currentItems = doc.brainstormItems.ifEmpty {
            doc.brainstormPrompts.map { com.atol.meetary.data.local.BrainstormItem(question = it) }
        }
        if (index !in currentItems.indices) return false
        val updated = currentItems.toMutableList().apply { removeAt(index) }
        dao.updateDocumentBreakdown(
            doc.copy(
                brainstormItems = updated,
                brainstormPrompts = updated.map { it.question },
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun applyAiEditToDocumentBrainstorming(docId: String, instruction: String): Result<String> {
        val cleaned = instruction.trim()
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Edit instruction is empty"))
        val apiKey = apiKeyVault.getApiKey()
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("Google AI Studio API key is not set."))
        }
        val doc = dao.getDocumentBreakdown(docId)
            ?: return Result.failure(IllegalStateException("Document not found"))
        val settings = settingsStore.getCurrentSettings()
        val prompt = GeminiPrompts.buildAiEditBrainstormingPrompt(
            doc = doc,
            userInstruction = cleaned,
            summaryLanguage = settings.summaryLanguage,
            appLanguage = settings.appLanguage,
            glossaryTerms = settings.glossaryTerms
        )

        return runCatching {
            val callResult = executeWithRateLimitRetry {
                geminiApiClient.editDocumentBrainstormingWithAi(
                    apiKey = apiKey,
                    modelId = settings.modelId,
                    prompt = prompt,
                    systemInstruction = GeminiPrompts.resolveBaseSystemPrompt(settings.customBasePrompt)
                )
            }
            recordTokenUsage(null, settings.modelId, TokenOperation.EDIT, callResult.usage)
            val edited = callResult.value
            val updatedItems = edited.brainstormItems.map { item ->
                item.copy(question = stripLeadingListMarker(item.question))
            }.filter { it.question.isNotEmpty() }
            if (updatedItems.isEmpty()) {
                error("AI tidak mengembalikan daftar brainstorming.")
            }
            dao.updateDocumentBreakdown(
                doc.copy(
                    brainstormItems = updatedItems,
                    brainstormPrompts = updatedItems.map { it.question },
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            "Pembaruan ${updatedItems.size} pertanyaan brainstorming sudah diterapkan."
        }.recoverCatching { err ->
            throw IllegalStateException(diagnoseGeminiError(err, settings.modelId), err)
        }
    }

    suspend fun deleteDocumentBreakdown(docId: String) {
        documentReader.deleteSourceCopy(docId)
        dao.deleteDocumentBreakdown(docId)
    }

    suspend fun deleteDocumentBreakdowns(docIds: Collection<String>) {
        docIds.forEach { id ->
            documentReader.deleteSourceCopy(id)
            dao.deleteDocumentBreakdown(id)
        }
    }

    fun formatMindMapAsMarkdown(doc: DocumentBreakdownEntity): String =
        EditorialExporter.formatMindMapAsMarkdown(doc)

    suspend fun exportMindMapPdf(uri: Uri, docId: String) {
        val doc = dao.getDocumentBreakdown(docId) ?: error("Document not found")
        EditorialExporter.writeMindMapPdfToUri(context, uri, doc)
    }

    suspend fun createShareableMindMapPdfUri(docId: String): ExportedPdfResult {
        val doc = dao.getDocumentBreakdown(docId) ?: error("Document not found")
        return EditorialExporter.createShareableMindMapPdfUri(context, doc)
    }

    suspend fun exportMarkdownById(uri: Uri, meetingId: String) {
        val details = dao.getMeetingDetails(meetingId) ?: error("Meeting not found")
        EditorialExporter.writeMarkdownToUri(context, uri, details)
    }

    suspend fun exportEditorialPdfById(uri: Uri, meetingId: String) {
        val details = dao.getMeetingDetails(meetingId) ?: error("Meeting not found")
        EditorialExporter.writeEditorialPdfToUri(context, uri, details)
    }

    suspend fun createShareableMomPdfUri(meetingId: String): ExportedPdfResult {
        val details = dao.getMeetingDetails(meetingId) ?: error("Meeting not found")
        return EditorialExporter.createShareableMomPdfUri(context, details)
    }

    private fun appendChildToNode(
        current: MindMapNode,
        targetParentId: String,
        newChild: MindMapNode
    ): MindMapNode {
        if (current.id == targetParentId) {
            return current.copy(children = current.children + newChild)
        }
        return current.copy(
            children = current.children.map { child ->
                appendChildToNode(child, targetParentId, newChild)
            }
        )
    }

    fun observeProjectTags(): Flow<List<String>> = dao.observeProjectTags()

    fun observeOpenActionTasks(): Flow<List<OpenActionTaskItem>> = dao.observeOpenActionTasks()

    fun observeOpenActionCount(): Flow<Int> = dao.observeOpenActionCount()

    fun observeMonthlyTokenUsage(): Flow<TokenUsageAggregate> =
        dao.observeTokenUsageSince(startOfCurrentMonthMillis())

    fun observeAllTimeTokenUsage(): Flow<TokenUsageAggregate> = dao.observeAllTimeTokenUsage()

    fun observeTodayRequestCountForModel(modelId: String): Flow<Int> =
        dao.observeRequestCountForModelSince(normalizeModelId(modelId), startOfTodayMillis())

    fun observeLastMinuteRequestCountForModel(modelId: String): Flow<Int> =
        observeLiveUsageForModel(modelId).map { it.requestsLastMinute }

    // Real-time per-model usage (RPD, RPM, TPM, today tokens) with a 2s rolling clock ticker.
    fun observeLiveUsageForModel(modelId: String): Flow<ModelLiveUsage> {
        val cleanModel = normalizeModelId(modelId)
        val clockFlow = flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(2_000L)
            }
        }
        return combine(
            dao.observeTokenUsageRowsSince(startOfTodayMillis()),
            clockFlow
        ) { rows, now ->
            val startOfToday = startOfTodayMillis()
            val minuteCutoff = now - 60_000L
            val modelRows = rows.filter {
                normalizeModelId(it.modelId).equals(cleanModel, ignoreCase = true) &&
                    it.createdAtMillis >= startOfToday
            }
            val minuteRows = modelRows.filter { it.createdAtMillis >= minuteCutoff }
            ModelLiveUsage(
                requestsToday = modelRows.size,
                tokensToday = modelRows.sumOf { it.totalTokens.toLong() },
                requestsLastMinute = minuteRows.size,
                tokensLastMinute = minuteRows.sumOf { it.totalTokens.toLong() }
            )
        }
    }

    fun observeTodayRequestCountsByModel(): Flow<Map<String, Int>> {
        return dao.observeTokenUsageRowsSince(startOfTodayMillis()).map { rows ->
            val startOfToday = startOfTodayMillis()
            rows.filter { it.createdAtMillis >= startOfToday }
                .groupingBy { normalizeModelId(it.modelId).lowercase() }
                .eachCount()
        }
    }

    suspend fun getLiveUsageSnapshotForModel(modelId: String): ModelLiveUsage {
        val cleanModel = normalizeModelId(modelId)
        val now = System.currentTimeMillis()
        val minuteCutoff = now - 60_000L
        val rows = dao.getTokenUsageRowsForModelSince(cleanModel, startOfTodayMillis())
        val minuteRows = rows.filter { it.createdAtMillis >= minuteCutoff }
        return ModelLiveUsage(
            requestsToday = rows.size,
            tokensToday = rows.sumOf { it.totalTokens.toLong() },
            requestsLastMinute = minuteRows.size,
            tokensLastMinute = minuteRows.sumOf { it.totalTokens.toLong() }
        )
    }

    suspend fun diagnoseGeminiError(error: Throwable, modelId: String): String {
        val cleanModel = normalizeModelId(modelId)
        val usage = runCatching { getLiveUsageSnapshotForModel(cleanModel) }.getOrDefault(ModelLiveUsage())
        val modelMeta = GeminiModelCatalog.findById(cleanModel)
        return formatGeminiErrorDiagnosis(error, cleanModel, usage, modelMeta)
    }

    suspend fun fetchAvailableModels(apiKeyOverride: String = ""): Result<List<GeminiModelOption>> {
        val key = apiKeyOverride.trim().ifEmpty { apiKeyVault.getApiKey() }
        return geminiApiClient.listAvailableModels(key)
    }

    fun observeMeetingDetails(meetingId: String): Flow<MeetingWithDetails?> =
        dao.observeMeetingDetails(meetingId)

    fun observeChunks(meetingId: String): Flow<List<AudioChunkEntity>> =
        dao.observeChunksForMeeting(meetingId)

    fun observeBookmarks(meetingId: String): Flow<List<MeetingBookmarkEntity>> =
        dao.observeBookmarksForMeeting(meetingId)

    suspend fun createMeetingSession(
        initialTitle: String,
        projectTag: String = "",
        template: MeetingTemplate? = null,
        projectId: String? = null,
        location: String = ""
    ): MeetingEntity {
        val now = System.currentTimeMillis()
        val settings = settingsStore.getCurrentSettings()
        val linkedProject = projectId?.let { dao.getProject(it) }
        val resolvedTag = projectTag.trim().ifBlank { linkedProject?.name.orEmpty() }
        val meeting = MeetingEntity(
            id = UUID.randomUUID().toString(),
            title = initialTitle.trim().ifEmpty { "Rapat" },
            createdAtMillis = now,
            updatedAtMillis = now,
            status = MeetingStatus.RECORDING,
            modelUsed = settings.modelId,
            projectTag = resolvedTag,
            template = template ?: settings.defaultTemplate,
            projectId = linkedProject?.id,
            location = location.trim()
        )
        dao.insertMeeting(meeting)
        return meeting
    }

    suspend fun importExternalAudio(
        uri: Uri,
        projectTag: String = "",
        template: MeetingTemplate? = null,
        projectId: String? = null
    ): String {
        val now = System.currentTimeMillis()
        val settings = settingsStore.getCurrentSettings()
        val linkedProject = projectId?.let { dao.getProject(it) }
        val resolvedTag = projectTag.trim().ifBlank { linkedProject?.name.orEmpty() }
        val meetingId = UUID.randomUUID().toString()
        val importTaskId = "import_$meetingId"

        processingCenter.startOrUpdateTask(
            id = importTaskId,
            title = "Sedang memecah audio...",
            detail = "Menyiapkan dan memotong audio per ${settings.chunkDurationMinutes} menit",
            indeterminate = true
        )

        val imported = try {
            audioImportChunker.importAndSplit(
                uri = uri,
                meetingId = meetingId,
                chunkDurationMinutes = settings.chunkDurationMinutes,
                onStatus = { statusText ->
                    processingCenter.startOrUpdateTask(
                        id = importTaskId,
                        title = "Sedang memecah audio...",
                        detail = statusText,
                        indeterminate = true
                    )
                }
            )
        } catch (err: Throwable) {
            processingCenter.finishTaskFailure(
                id = importTaskId,
                resultTitle = "Gagal mengimpor audio",
                errorDetail = err.localizedMessage ?: "File audio tidak dapat diproses"
            )
            throw err
        }

        val meeting = MeetingEntity(
            id = meetingId,
            title = imported.displayTitle,
            createdAtMillis = now,
            updatedAtMillis = now,
            durationMillis = imported.totalDurationMillis,
            status = MeetingStatus.FINALIZING,
            modelUsed = settings.modelId,
            projectTag = resolvedTag,
            template = template ?: settings.defaultTemplate,
            projectId = linkedProject?.id
        )
        dao.insertMeeting(meeting)

        imported.segments.forEach { segment ->
            val chunk = AudioChunkEntity(
                id = UUID.randomUUID().toString(),
                meetingId = meetingId,
                sequenceIndex = segment.sequenceIndex,
                filePath = segment.file.absolutePath,
                startOffsetMillis = segment.startOffsetMillis,
                durationMillis = segment.durationMillis,
                fileSizeBytes = segment.file.length(),
                status = ChunkStatus.QUEUED,
                updatedAtMillis = now
            )
            dao.insertChunk(chunk)
        }

        processingCenter.clearTaskSilently(importTaskId)
        triggerBackgroundProcessing()
        return meetingId
    }

    suspend fun updateMeetingTitle(meetingId: String, title: String) {
        val cleaned = title.trim()
        if (cleaned.isNotEmpty()) {
            dao.updateMeetingTitle(meetingId, cleaned, System.currentTimeMillis())
        }
    }

    suspend fun updateMeetingProjectTag(meetingId: String, projectTag: String) {
        dao.updateMeetingProjectTag(meetingId, projectTag.trim(), System.currentTimeMillis())
    }

    suspend fun updateMeetingLocation(meetingId: String, location: String) {
        dao.updateMeetingLocation(meetingId, location.trim(), System.currentTimeMillis())
    }

    suspend fun addMeetingPhotoFromUri(
        meetingId: String,
        uri: Uri,
        caption: String = ""
    ): Result<MeetingPhotoEntity> = runCatching {
        val savedFile = PhotoWatermarkManager.importPhotoFromUri(context, meetingId, uri)
        val photo = MeetingPhotoEntity(
            id = UUID.randomUUID().toString(),
            meetingId = meetingId,
            filePath = savedFile.absolutePath,
            caption = caption.trim(),
            createdAtMillis = System.currentTimeMillis()
        )
        dao.insertPhoto(photo)
        photo
    }

    suspend fun addMeetingPhotoFromFile(
        meetingId: String,
        tempFile: File,
        caption: String = ""
    ): Result<MeetingPhotoEntity> = runCatching {
        val savedFile = PhotoWatermarkManager.importPhotoFromFile(context, meetingId, tempFile)
        val photo = MeetingPhotoEntity(
            id = UUID.randomUUID().toString(),
            meetingId = meetingId,
            filePath = savedFile.absolutePath,
            caption = caption.trim(),
            createdAtMillis = System.currentTimeMillis()
        )
        dao.insertPhoto(photo)
        photo
    }

    suspend fun deleteMeetingPhoto(photoId: String) {
        val photo = dao.getPhoto(photoId)
        if (photo != null) {
            runCatching { File(photo.filePath).delete() }
        }
        dao.deletePhoto(photoId)
    }

    suspend fun updateMeetingTemplate(meetingId: String, template: MeetingTemplate) {
        dao.updateMeetingTemplate(meetingId, template, System.currentTimeMillis())
    }

    suspend fun updateMeetingOverview(meetingId: String, overview: String) {
        dao.updateMeetingOverview(meetingId, overview.trim(), System.currentTimeMillis())
    }

    suspend fun updateMeetingDecisions(meetingId: String, decisions: List<String>) {
        val cleaned = decisions.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() }
        dao.updateMeetingDecisions(meetingId, cleaned, System.currentTimeMillis())
    }

    suspend fun updateMeetingParticipants(meetingId: String, participants: List<String>) {
        val cleaned = participants.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() }
        dao.updateMeetingParticipants(meetingId, cleaned, System.currentTimeMillis())
    }

    suspend fun updateMeetingAgenda(meetingId: String, agenda: List<String>) {
        val cleaned = agenda.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() }
        dao.updateMeetingAgenda(meetingId, cleaned, System.currentTimeMillis())
    }

    suspend fun updateMeetingOpenIssues(meetingId: String, openIssues: List<String>) {
        val cleaned = openIssues.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() }
        dao.updateMeetingOpenIssues(meetingId, cleaned, System.currentTimeMillis())
    }

    suspend fun updateMeetingDuration(meetingId: String, durationMillis: Long) {
        dao.updateMeetingDuration(meetingId, durationMillis, System.currentTimeMillis())
    }

    suspend fun addBookmark(meetingId: String, offsetMillis: Long, note: String): MeetingBookmarkEntity {
        val bookmark = MeetingBookmarkEntity(
            id = UUID.randomUUID().toString(),
            meetingId = meetingId,
            offsetMillis = offsetMillis.coerceAtLeast(0L),
            note = note.trim(),
            createdAtMillis = System.currentTimeMillis()
        )
        dao.insertBookmark(bookmark)
        return bookmark
    }

    suspend fun deleteBookmark(bookmarkId: String) {
        dao.deleteBookmark(bookmarkId)
    }

    suspend fun enqueueRecordedChunk(
        meetingId: String,
        sequenceIndex: Int,
        file: File,
        startOffsetMillis: Long,
        durationMillis: Long,
        isSilent: Boolean = false
    ): AudioChunkEntity {
        val settings = settingsStore.getCurrentSettings()
        val shouldSkip = isSilent && (settings.skipSilentChunks || durationMillis < MIN_SPEECH_CHUNK_MS)
        val chunk = AudioChunkEntity(
            id = UUID.randomUUID().toString(),
            meetingId = meetingId,
            sequenceIndex = sequenceIndex,
            filePath = file.absolutePath,
            startOffsetMillis = startOffsetMillis,
            durationMillis = durationMillis,
            fileSizeBytes = file.length(),
            status = if (shouldSkip) ChunkStatus.SKIPPED_SILENT else ChunkStatus.QUEUED,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.insertChunk(chunk)
        if (!shouldSkip) {
            triggerBackgroundProcessing()
        }
        return chunk
    }

    suspend fun markRecordingStoppedAndFinalize(meetingId: String, finalDurationMillis: Long) {
        val now = System.currentTimeMillis()
        dao.updateMeetingDuration(meetingId, finalDurationMillis, now)
        val chunks = dao.getChunksForMeeting(meetingId)
        val durLabel = formatTimestamp(finalDurationMillis)
        if (chunks.isEmpty() || chunks.all { it.status == ChunkStatus.SKIPPED_SILENT }) {
            dao.updateMeetingStatus(
                meetingId = meetingId,
                status = MeetingStatus.ATTENTION_NEEDED,
                lastError = "Rekaman terlalu singkat atau tidak terdengar percakapan ($durLabel). Ringkasan tidak dibuat agar AI tidak mengarang isi rapat.",
                updatedAt = now
            )
            return
        }
        dao.updateMeetingStatus(
            meetingId = meetingId,
            status = MeetingStatus.FINALIZING,
            lastError = null,
            updatedAt = now
        )
        triggerBackgroundProcessing()
    }

    fun triggerBackgroundProcessing() {
        repoScope.launch {
            val allSucceeded = processPendingQueue()
            if (!allSucceeded) {
                scheduleOfflineRetryWorker()
            }
        }
    }

    // Runs sequentially under a mutex with RPM pacing, 429 retry, and live foreground notifications.
    suspend fun processPendingQueue(): Boolean = processingMutex.withLock {
        val nowStart = System.currentTimeMillis()
        dao.resetStaleProcessingChunks(olderThanMillis = nowStart - 180_000L, nowMillis = nowStart)
        val apiKey = apiKeyVault.getApiKey()
        val settings = settingsStore.getCurrentSettings()
        val modelMeta = GeminiModelCatalog.findById(settings.modelId)
        val minSpacingMs = computeMinChunkSpacingMillis(modelMeta.rpmLimit)
        var encounteredFailure = false
        var lastRequestFinishedAt = 0L
        val triedInThisPass = mutableSetOf<String>()
        val queueTaskId = "meeting_queue"
        var startedQueueNotification = false

        try {
            while (true) {
                val nextChunk = dao.getPendingOrFailedChunks()
                    .firstOrNull { it.id !in triedInThisPass }
                    ?: break

                triedInThisPass += nextChunk.id

                if (apiKey.isBlank()) {
                    markChunkFailed(nextChunk, "Google AI Studio API key is not set.")
                    encounteredFailure = true
                    continue
                }

                val meeting = dao.getMeeting(nextChunk.meetingId) ?: continue
                val allMeetingChunks = dao.getChunksForMeeting(meeting.id)
                val totalCount = allMeetingChunks.size.coerceAtLeast(1)
                val doneCount = allMeetingChunks.count { it.status == ChunkStatus.DONE || it.status == ChunkStatus.SKIPPED_SILENT }

                startedQueueNotification = true
                if (lastRequestFinishedAt > 0L && minSpacingMs > 0L) {
                    val elapsed = System.currentTimeMillis() - lastRequestFinishedAt
                    if (elapsed < minSpacingMs) {
                        val waitMs = minSpacingMs - elapsed
                        processingCenter.startOrUpdateTask(
                            id = queueTaskId,
                            title = "Menyiapkan segmen berikutnya ($doneCount/$totalCount)...",
                            detail = "${meeting.title} · Jeda kuota RPM untuk segmen #${nextChunk.sequenceIndex}",
                            progressCurrent = doneCount,
                            progressTotal = totalCount,
                            indeterminate = false
                        )
                        delay(waitMs)
                    }
                }

                processingCenter.startOrUpdateTask(
                    id = queueTaskId,
                    title = "Memproses transkrip ($doneCount/$totalCount)",
                    detail = "${meeting.title} · Segmen #${nextChunk.sequenceIndex} sedang dianalisis Gemini",
                    progressCurrent = doneCount,
                    progressTotal = totalCount,
                    indeterminate = false
                )

                val success = processSingleChunk(
                    chunk = nextChunk,
                    meeting = meeting,
                    apiKey = apiKey,
                    modelId = settings.modelId,
                    queueTaskId = queueTaskId,
                    doneCount = doneCount,
                    totalCount = totalCount
                )
                lastRequestFinishedAt = System.currentTimeMillis()
                if (!success) {
                    encounteredFailure = true
                }
            }

            val meetingsToFinalize = dao.getMeetingsAwaitingSummary()
            for (meeting in meetingsToFinalize) {
                val chunks = dao.getChunksForMeeting(meeting.id)
                if (chunks.isEmpty()) continue
                val hasUnfinished = chunks.any { it.status == ChunkStatus.QUEUED || it.status == ChunkStatus.PROCESSING }
                val hasFailed = chunks.any { it.status == ChunkStatus.FAILED }
                when {
                    hasUnfinished -> continue
                    hasFailed -> {
                        val firstError = chunks.firstOrNull { it.status == ChunkStatus.FAILED }?.errorMessage
                            ?: "Sebagian segmen gagal diproses"
                        dao.updateMeetingStatus(
                            meetingId = meeting.id,
                            status = MeetingStatus.ATTENTION_NEEDED,
                            lastError = firstError,
                            updatedAt = System.currentTimeMillis()
                        )
                        processingCenter.finishTaskFailure(
                            id = "meeting_${meeting.id}",
                            resultTitle = "Proses rapat butuh perhatian",
                            errorDetail = "${meeting.title} · $firstError"
                        )
                        encounteredFailure = true
                    }
                    else -> {
                        startedQueueNotification = true
                        processingCenter.startOrUpdateTask(
                            id = queueTaskId,
                            title = "Sedang merangkum MoM rapat...",
                            detail = "${meeting.title} · Menggabungkan ${chunks.size} segmen menjadi ringkasan akhir",
                            indeterminate = true
                        )
                        if (lastRequestFinishedAt > 0L && minSpacingMs > 0L) {
                            val elapsed = System.currentTimeMillis() - lastRequestFinishedAt
                            if (elapsed < minSpacingMs) {
                                delay(minSpacingMs - elapsed)
                            }
                        }
                        val merged = finalizeMeetingSummaryInternal(meeting, chunks, apiKey, settings.modelId, queueTaskId)
                        lastRequestFinishedAt = System.currentTimeMillis()
                        if (!merged) encounteredFailure = true
                    }
                }
            }
        } finally {
            if (startedQueueNotification) {
                processingCenter.clearTaskSilently(queueTaskId)
            }
        }

        !encounteredFailure
    }

    suspend fun retryMeetingProcessing(meetingId: String) {
        val chunks = dao.getChunksForMeeting(meetingId)
        val now = System.currentTimeMillis()
        for (chunk in chunks) {
            if (chunk.status == ChunkStatus.FAILED) {
                dao.updateChunk(
                    chunk.copy(
                        status = ChunkStatus.QUEUED,
                        errorMessage = null,
                        updatedAtMillis = now
                    )
                )
            }
        }
        dao.updateMeetingStatus(
            meetingId = meetingId,
            status = MeetingStatus.FINALIZING,
            lastError = null,
            updatedAt = now
        )
        triggerBackgroundProcessing()
    }

    suspend fun retrySingleChunk(chunkId: String) {
        val chunk = dao.getChunk(chunkId) ?: return
        dao.updateChunk(
            chunk.copy(
                status = ChunkStatus.QUEUED,
                errorMessage = null,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
        val meeting = dao.getMeeting(chunk.meetingId)
        if (meeting != null && meeting.status != MeetingStatus.RECORDING) {
            dao.updateMeetingStatus(
                meetingId = meeting.id,
                status = MeetingStatus.FINALIZING,
                lastError = null,
                updatedAt = System.currentTimeMillis()
            )
        }
        triggerBackgroundProcessing()
    }

    suspend fun regenerateSummary(meetingId: String, templateOverride: MeetingTemplate? = null) {
        val meeting = dao.getMeeting(meetingId) ?: return
        if (templateOverride != null) {
            dao.updateMeetingTemplate(meetingId, templateOverride, System.currentTimeMillis())
        }
        val chunks = dao.getChunksForMeeting(meetingId)
        if (chunks.none { it.status == ChunkStatus.DONE }) {
            retryMeetingProcessing(meetingId)
            return
        }
        dao.updateMeetingStatus(
            meetingId = meeting.id,
            status = MeetingStatus.FINALIZING,
            lastError = null,
            updatedAt = System.currentTimeMillis()
        )
        triggerBackgroundProcessing()
    }

    suspend fun askMeetingQuestion(meetingId: String, question: String): Result<MeetingQaEntity> {
        val cleaned = question.trim()
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Question is empty"))
        val apiKey = apiKeyVault.getApiKey()
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("Google AI Studio API key is not set."))
        }
        val details = dao.getMeetingDetails(meetingId)
            ?: return Result.failure(IllegalStateException("Meeting not found"))
        val settings = settingsStore.getCurrentSettings()
        val prompt = GeminiPrompts.buildAskMeetingPrompt(
            details = details,
            question = cleaned,
            summaryLanguage = settings.summaryLanguage,
            appLanguage = settings.appLanguage
        )

        return runCatching {
            val callResult = geminiApiClient.askMeetingQuestion(
                apiKey = apiKey,
                modelId = settings.modelId,
                prompt = prompt,
                systemInstruction = GeminiPrompts.resolveBaseSystemPrompt(settings.customBasePrompt)
            )
            recordTokenUsage(meetingId, settings.modelId, TokenOperation.QA, callResult.usage)
            val entity = MeetingQaEntity(
                id = UUID.randomUUID().toString(),
                meetingId = meetingId,
                question = cleaned,
                answer = callResult.value.trim(),
                createdAtMillis = System.currentTimeMillis()
            )
            dao.insertQa(entity)
            entity
        }.recoverCatching { err ->
            throw IllegalStateException(diagnoseGeminiError(err, settings.modelId), err)
        }
    }

    suspend fun applyAiEditToMeeting(meetingId: String, instruction: String): Result<String> {
        val cleaned = instruction.trim()
        if (cleaned.isEmpty()) return Result.failure(IllegalArgumentException("Edit instruction is empty"))
        val apiKey = apiKeyVault.getApiKey()
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("Google AI Studio API key is not set."))
        }
        val details = dao.getMeetingDetails(meetingId)
            ?: return Result.failure(IllegalStateException("Meeting not found"))
        val settings = settingsStore.getCurrentSettings()
        val prompt = GeminiPrompts.buildAiEditMeetingPrompt(
            details = details,
            userInstruction = cleaned,
            summaryLanguage = settings.summaryLanguage,
            appLanguage = settings.appLanguage,
            glossaryTerms = settings.glossaryTerms
        )

        return runCatching {
            val callResult = executeWithRateLimitRetry {
                geminiApiClient.editMeetingSummaryWithAi(
                    apiKey = apiKey,
                    modelId = settings.modelId,
                    prompt = prompt,
                    systemInstruction = GeminiPrompts.resolveBaseSystemPrompt(settings.customBasePrompt)
                )
            }
            recordTokenUsage(meetingId, settings.modelId, TokenOperation.EDIT, callResult.usage)
            val edited = callResult.value

            val existingByDesc = details.actionItems.associateBy {
                stripLeadingListMarker(it.description).lowercase()
            }
            val mergedActions = edited.actionItems
                .map { it.copy(description = stripLeadingListMarker(it.description)) }
                .filter { it.description.isNotBlank() }
                .mapIndexed { idx, item ->
                    val desc = item.description
                    val existing = existingByDesc[desc.lowercase()]
                    ActionItemEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        meetingId = meetingId,
                        description = desc,
                        owner = item.owner.trim(),
                        dueHint = item.dueHint.trim(),
                        isCompleted = existing?.isCompleted ?: false,
                        sortOrder = idx,
                        reminderAtMillis = existing?.reminderAtMillis
                    )
                }

            val updatedMeeting = details.meeting.copy(
                participants = edited.participants.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() }.distinct(),
                agenda = edited.agenda.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                overview = edited.overview.trim().ifBlank { details.meeting.overview },
                discussionTopics = edited.discussionTopics
                    .map { t ->
                        t.copy(
                            topic = stripLeadingListMarker(t.topic),
                            summary = t.summary.trim(),
                            outcome = t.outcome.trim()
                        )
                    }
                    .filter { it.topic.isNotEmpty() || it.summary.isNotEmpty() },
                decisions = edited.decisions.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                openIssues = edited.openIssues.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                updatedAtMillis = System.currentTimeMillis()
            )

            dao.replaceSummaryAndActionItems(updatedMeeting, mergedActions)
            buildConciseAiEditNotification(
                previous = details,
                updatedMeeting = updatedMeeting,
                updatedActions = mergedActions
            )
        }.recoverCatching { err ->
            throw IllegalStateException(diagnoseGeminiError(err, settings.modelId), err)
        }
    }

    suspend fun addActionItem(
        meetingId: String,
        description: String,
        owner: String,
        dueHint: String
    ) {
        val cleaned = description.trim()
        if (cleaned.isEmpty()) return
        val nextOrder = dao.nextActionItemSortOrder(meetingId)
        dao.insertActionItem(
            ActionItemEntity(
                id = UUID.randomUUID().toString(),
                meetingId = meetingId,
                description = cleaned,
                owner = owner.trim(),
                dueHint = dueHint.trim(),
                isCompleted = false,
                sortOrder = nextOrder
            )
        )
    }

    suspend fun updateActionItem(item: ActionItemEntity) {
        dao.updateActionItem(item)
    }

    suspend fun deleteActionItem(actionItemId: String) {
        ActionReminderScheduler.cancel(context, actionItemId)
        dao.deleteActionItem(actionItemId)
    }

    suspend fun toggleActionItem(actionItemId: String, completed: Boolean) {
        dao.setActionItemCompleted(actionItemId, completed)
        if (completed) {
            ActionReminderScheduler.cancel(context, actionItemId)
        }
    }

    suspend fun scheduleActionItemReminder(
        actionItem: ActionItemEntity,
        meetingTitle: String,
        triggerAtMillis: Long
    ) {
        dao.setActionItemReminder(actionItem.id, triggerAtMillis)
        ActionReminderScheduler.schedule(
            context = context,
            actionItemId = actionItem.id,
            taskDescription = actionItem.description,
            meetingTitle = meetingTitle,
            triggerAtMillis = triggerAtMillis
        )
    }

    suspend fun clearActionItemReminder(actionItemId: String) {
        dao.setActionItemReminder(actionItemId, null)
        ActionReminderScheduler.cancel(context, actionItemId)
    }

    suspend fun deleteMeeting(meetingId: String) {
        val details = dao.getMeetingDetails(meetingId)
        details?.actionItems?.forEach { item ->
            ActionReminderScheduler.cancel(context, item.id)
        }
        details?.chunks?.forEach { chunk ->
            runCatching { File(chunk.filePath).delete() }
        }
        details?.photos?.forEach { photo ->
            runCatching { File(photo.filePath).delete() }
        }
        PhotoWatermarkManager.deleteMeetingPhotosDir(context, meetingId)
        dao.deleteMeeting(meetingId)
    }

    suspend fun deleteMeetings(meetingIds: Collection<String>) {
        meetingIds.forEach { id ->
            deleteMeeting(id)
        }
    }

    suspend fun testApiConnection(apiKey: String, modelId: String): ConnectionCheckResult =
        geminiApiClient.testConnection(apiKey, modelId)

    fun formatMeetingAsMarkdown(details: MeetingWithDetails): String =
        SummaryMarkdownFormatter.format(details)

    suspend fun exportMarkdown(uri: Uri, details: MeetingWithDetails) {
        EditorialExporter.writeMarkdownToUri(context, uri, details)
    }

    suspend fun exportEditorialPdf(uri: Uri, details: MeetingWithDetails) {
        EditorialExporter.writeEditorialPdfToUri(context, uri, details)
    }

    suspend fun exportEncryptedBackup(uri: Uri, passphrase: String): Int =
        EncryptedBackupManager.exportToUri(context, uri, dao, passphrase)

    suspend fun restoreEncryptedBackup(uri: Uri, passphrase: String): Int =
        EncryptedBackupManager.restoreFromUri(context, uri, dao, passphrase)

    private suspend fun processSingleChunk(
        chunk: AudioChunkEntity,
        meeting: MeetingEntity,
        apiKey: String,
        modelId: String,
        queueTaskId: String,
        doneCount: Int,
        totalCount: Int
    ): Boolean {
        val file = File(chunk.filePath)
        if (!file.exists() || file.length() == 0L) {
            markChunkFailed(chunk, "Audio file for segment #${chunk.sequenceIndex} is unavailable.")
            return false
        }

        val now = System.currentTimeMillis()
        dao.updateChunk(
            chunk.copy(
                status = ChunkStatus.PROCESSING,
                attempts = chunk.attempts + 1,
                errorMessage = null,
                updatedAtMillis = now
            )
        )

        val settings = settingsStore.getCurrentSettings()
        val prompt = GeminiPrompts.buildChunkExtractionPrompt(
            meetingTitle = meeting.title,
            chunkIndex = chunk.sequenceIndex,
            startOffsetFormatted = formatTimestamp(chunk.startOffsetMillis),
            summaryLanguage = settings.summaryLanguage,
            appLanguage = settings.appLanguage,
            glossaryTerms = settings.glossaryTerms
        )

        return runCatching {
            val callResult = executeWithRateLimitRetry(
                onRateLimitWait = { waitMs ->
                    val waitSec = (waitMs / 1000L).coerceAtLeast(1L)
                    processingCenter.startOrUpdateTask(
                        id = queueTaskId,
                        title = "Menunggu batas kuota Gemini ($doneCount/$totalCount)",
                        detail = "${meeting.title} · Mengulang segmen #${chunk.sequenceIndex} dalam $waitSec dtk",
                        progressCurrent = doneCount,
                        progressTotal = totalCount,
                        indeterminate = false
                    )
                }
            ) {
                geminiApiClient.analyzeAudioChunk(
                    apiKey = apiKey,
                    modelId = modelId,
                    audioFile = file,
                    prompt = prompt,
                    systemInstruction = GeminiPrompts.resolveBaseSystemPrompt(settings.customBasePrompt)
                )
            }
            recordTokenUsage(meeting.id, modelId, TokenOperation.CHUNK, callResult.usage)
            val rawExtracted = callResult.value
            val meaningful = isMeaningfulChunkExtract(rawExtracted)
            val extracted = if (meaningful) {
                rawExtracted
            } else {
                ChunkExtractionPayload(hasSpeech = false)
            }
            val preview = if (meaningful) {
                extracted.summaryNotes
                    .ifBlank { extracted.transcript }
                    .take(220)
            } else {
                "Tidak ada percakapan terdeteksi pada segmen ini."
            }
            dao.updateChunk(
                chunk.copy(
                    status = ChunkStatus.DONE,
                    extractedJson = json.encodeToString(extracted),
                    transcriptPreview = preview,
                    errorMessage = null,
                    attempts = chunk.attempts + 1,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            true
        }.getOrElse { error ->
            markChunkFailed(chunk, diagnoseGeminiError(error, modelId))
            false
        }
    }

    private suspend fun finalizeMeetingSummaryInternal(
        meeting: MeetingEntity,
        chunks: List<AudioChunkEntity>,
        apiKey: String,
        modelId: String,
        queueTaskId: String
    ): Boolean {
        if (apiKey.isBlank()) {
            val errMsg = "Google AI Studio API key is not set."
            dao.updateMeetingStatus(
                meetingId = meeting.id,
                status = MeetingStatus.ATTENTION_NEEDED,
                lastError = errMsg,
                updatedAt = System.currentTimeMillis()
            )
            processingCenter.finishTaskFailure("meeting_${meeting.id}", "Ringkasan rapat gagal", "${meeting.title} · $errMsg")
            return false
        }

        val extracts = chunks.sortedBy { it.sequenceIndex }.mapNotNull { chunk ->
            val raw = chunk.extractedJson ?: return@mapNotNull null
            val payload = runCatching { json.decodeFromString<ChunkExtractionPayload>(raw) }.getOrNull()
                ?: return@mapNotNull null
            chunk.sequenceIndex to payload
        }

        val meaningfulExtracts = extracts.filter { isMeaningfulChunkExtract(it.second) }

        if (meaningfulExtracts.isEmpty()) {
            val durLabel = formatTimestamp(meeting.durationMillis)
            val errMsg = "Tidak ada percakapan yang terdeteksi pada rekaman ini ($durLabel). Ringkasan tidak dibuat agar AI tidak mengarang isi rapat."
            dao.updateMeetingStatus(
                meetingId = meeting.id,
                status = MeetingStatus.ATTENTION_NEEDED,
                lastError = errMsg,
                updatedAt = System.currentTimeMillis()
            )
            processingCenter.finishTaskFailure("meeting_${meeting.id}", "Tidak ada suara terdeteksi", "${meeting.title} · $errMsg")
            return true
        }

        val settings = settingsStore.getCurrentSettings()
        val bookmarks = dao.getBookmarksForMeeting(meeting.id)
        val prompt = GeminiPrompts.buildFinalMergePrompt(
            meetingTitle = meeting.title,
            template = meeting.template,
            chunkExtracts = meaningfulExtracts,
            bookmarks = bookmarks,
            summaryLanguage = settings.summaryLanguage,
            appLanguage = settings.appLanguage,
            glossaryTerms = settings.glossaryTerms
        )

        return runCatching {
            val callResult = executeWithRateLimitRetry(
                onRateLimitWait = { waitMs ->
                    val waitSec = (waitMs / 1000L).coerceAtLeast(1L)
                    processingCenter.startOrUpdateTask(
                        id = queueTaskId,
                        title = "Menunggu batas kuota Gemini...",
                        detail = "${meeting.title} · Melanjutkan ringkasan MoM dalam $waitSec dtk",
                        indeterminate = true
                    )
                }
            ) {
                geminiApiClient.mergeMeetingSummary(
                    apiKey = apiKey,
                    modelId = modelId,
                    prompt = prompt,
                    systemInstruction = GeminiPrompts.resolveBaseSystemPrompt(settings.customBasePrompt)
                )
            }
            recordTokenUsage(meeting.id, modelId, TokenOperation.SUMMARY, callResult.usage)
            val finalSummary = callResult.value

            val shouldAdoptSuggestedTitle = isGenericMeetingTitle(meeting.title) &&
                finalSummary.suggestedTitle.isNotBlank()
            val resolvedTitle = if (shouldAdoptSuggestedTitle) {
                finalSummary.suggestedTitle.trim()
            } else {
                meeting.title
            }

            val actionEntities = finalSummary.actionItems
                .map { it.copy(description = stripLeadingListMarker(it.description)) }
                .filter { it.description.isNotBlank() }
                .mapIndexed { idx, item ->
                    ActionItemEntity(
                        id = UUID.randomUUID().toString(),
                        meetingId = meeting.id,
                        description = item.description,
                        owner = item.owner.trim(),
                        dueHint = item.dueHint.trim(),
                        isCompleted = false,
                        sortOrder = idx
                    )
                }

            val updatedMeeting = meeting.copy(
                title = resolvedTitle,
                participants = finalSummary.participants.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() }.distinct(),
                agenda = finalSummary.agenda.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                overview = finalSummary.overview.trim(),
                discussionTopics = finalSummary.discussionTopics
                    .map { t ->
                        t.copy(
                            topic = stripLeadingListMarker(t.topic),
                            summary = t.summary.trim(),
                            outcome = t.outcome.trim()
                        )
                    }
                    .filter { it.topic.isNotEmpty() || it.summary.isNotEmpty() },
                decisions = finalSummary.decisions.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                openIssues = finalSummary.openIssues.map { stripLeadingListMarker(it) }.filter { it.isNotEmpty() },
                status = MeetingStatus.COMPLETED,
                modelUsed = modelId,
                lastError = null,
                updatedAtMillis = System.currentTimeMillis()
            )

            dao.replaceSummaryAndActionItems(updatedMeeting, actionEntities)

            if (!settings.keepAudioFiles) {
                chunks.forEach { chunk ->
                    runCatching { File(chunk.filePath).delete() }
                }
            }
            processingCenter.finishTaskSuccess(
                id = "meeting_${meeting.id}",
                resultTitle = "Ringkasan rapat selesai",
                resultDetail = "$resolvedTitle · ${chunks.size} segmen selesai dirangkum"
            )
            true
        }.getOrElse { error ->
            val errMsg = diagnoseGeminiError(error, modelId)
            dao.updateMeetingStatus(
                meetingId = meeting.id,
                status = MeetingStatus.ATTENTION_NEEDED,
                lastError = errMsg,
                updatedAt = System.currentTimeMillis()
            )
            processingCenter.finishTaskFailure(
                id = "meeting_${meeting.id}",
                resultTitle = "Ringkasan rapat gagal",
                errorDetail = "${meeting.title} · $errMsg"
            )
            false
        }
    }

    private suspend fun recordTokenUsage(
        meetingId: String?,
        modelId: String,
        operation: TokenOperation,
        report: TokenUsageReport
    ) {
        val cleanModel = normalizeModelId(modelId)
        dao.insertTokenUsage(
            TokenUsageEntity(
                id = UUID.randomUUID().toString(),
                meetingId = meetingId,
                modelId = cleanModel,
                operation = operation,
                promptTokens = report.promptTokens.coerceAtLeast(0),
                outputTokens = report.outputTokens.coerceAtLeast(0),
                totalTokens = report.totalTokens.coerceAtLeast(0),
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    private suspend fun markChunkFailed(chunk: AudioChunkEntity, message: String) {
        dao.updateChunk(
            chunk.copy(
                status = ChunkStatus.FAILED,
                errorMessage = message,
                attempts = chunk.attempts + 1,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    private suspend fun <T> executeWithRateLimitRetry(
        maxAttempts: Int = 4,
        onRateLimitWait: ((Long) -> Unit)? = null,
        block: suspend () -> T
    ): T {
        var attempt = 0
        while (true) {
            attempt += 1
            try {
                return block()
            } catch (error: GeminiApiException) {
                val isTransient = error.statusCode == 429 || error.statusCode == 503
                if (!isTransient || attempt >= maxAttempts) {
                    throw error
                }
                val waitMillis = parseRetryAfterMillis(error.message, attempt)
                onRateLimitWait?.invoke(waitMillis)
                delay(waitMillis)
            }
        }
    }

    private fun scheduleOfflineRetryWorker() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<ChunkSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            CHUNK_SYNC_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    companion object {
        private const val CHUNK_SYNC_WORK_NAME = "meetary_chunk_sync"
        private const val MIN_SPEECH_CHUNK_MS = 2_500L

        private val BRACKETED_NOISE_TAG = Regex("""(\[[^\]]{1,40}\]|\([^)]{1,40}\))""")
        private val NO_SPEECH_PHRASES = listOf(
            "tidak ada suara",
            "tidak ada percakapan",
            "tidak terdengar suara",
            "tidak terdengar percakapan",
            "audio hening",
            "audio kosong",
            "rekaman kosong",
            "hening",
            "no speech",
            "no audible speech",
            "no spoken content",
            "silent audio",
            "audio is silent",
            "silence only",
            "background noise only",
            "unintelligible"
        )

        internal fun isMeaningfulChunkExtract(payload: ChunkExtractionPayload): Boolean {
            if (!payload.hasSpeech) return false
            val cleanedTranscript = BRACKETED_NOISE_TAG.replace(payload.transcript, " ")
                .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val cleanedNotes = BRACKETED_NOISE_TAG.replace(payload.summaryNotes, " ")
                .replace(Regex("""\s+"""), " ")
                .trim()

            val transcriptLower = cleanedTranscript.lowercase()
            val notesLower = cleanedNotes.lowercase()
            val transcriptLooksLikeNoSpeech = cleanedTranscript.isBlank() ||
                NO_SPEECH_PHRASES.any { transcriptLower == it || (cleanedTranscript.length < 70 && transcriptLower.contains(it)) }
            val notesLooksLikeNoSpeech = cleanedNotes.isBlank() ||
                NO_SPEECH_PHRASES.any { notesLower.contains(it) }

            if (transcriptLooksLikeNoSpeech && notesLooksLikeNoSpeech) return false

            val transcriptWords = cleanedTranscript.split(" ").filter { it.length >= 2 }
            if (transcriptWords.size >= 3 && !transcriptLooksLikeNoSpeech) return true

            val noteWords = cleanedNotes.split(" ").filter { it.length >= 2 }
            return !notesLooksLikeNoSpeech && noteWords.size >= 5 && !transcriptLooksLikeNoSpeech
        }

        fun removeNodeFromTree(current: MindMapNode, targetId: String): Pair<MindMapNode, Boolean> {
            var removedAny = false
            val keptChildren = mutableListOf<MindMapNode>()
            for (child in current.children) {
                if (child.id == targetId) {
                    removedAny = true
                } else {
                    val (updatedChild, childRemoved) = removeNodeFromTree(child, targetId)
                    if (childRemoved) removedAny = true
                    keptChildren += updatedChild
                }
            }
            return current.copy(children = keptChildren) to removedAny
        }

        fun findNodeIdByLabel(current: MindMapNode, label: String): String? {
            val needle = label.trim()
            if (needle.isEmpty()) return null
            for (child in current.children) {
                if (child.label.trim().equals(needle, ignoreCase = true)) {
                    return child.id
                }
                findNodeIdByLabel(child, needle)?.let { return it }
            }
            return null
        }

        fun countDescendants(node: MindMapNode): Int =
            node.children.sumOf { 1 + countDescendants(it) }

        private val LEADING_LIST_MARKER = Regex("""^(?:\d{1,3}\s*[.):]\s+|[-*•]\s+)""")

        fun stripLeadingListMarker(raw: String): String {
            var current = raw.trim()
            while (true) {
                val stripped = LEADING_LIST_MARKER.replaceFirst(current, "").trimStart()
                if (stripped == current) break
                current = stripped
            }
            return current
        }

        internal fun normalizeModelId(modelId: String): String =
            modelId.trim().removePrefix("models/").ifEmpty { GeminiModelCatalog.DEFAULT_MODEL_ID }

        internal fun buildConciseAiEditNotification(
            previous: MeetingWithDetails,
            updatedMeeting: MeetingEntity,
            updatedActions: List<ActionItemEntity>
        ): String {
            val changedSections = mutableListOf<String>()
            if (updatedMeeting.overview != previous.meeting.overview) {
                changedSections += "ikhtisar"
            }
            if (updatedMeeting.discussionTopics != previous.meeting.discussionTopics) {
                changedSections += "pembahasan"
            }
            if (updatedMeeting.decisions != previous.meeting.decisions) {
                changedSections += "keputusan"
            }
            val oldTasks = previous.actionItems.sortedBy { it.sortOrder }.map { "${it.description}|${it.owner}|${it.dueHint}" }
            val newTasks = updatedActions.sortedBy { it.sortOrder }.map { "${it.description}|${it.owner}|${it.dueHint}" }
            if (oldTasks != newTasks) {
                val added = updatedActions.size - previous.actionItems.size
                changedSections += if (added > 0) "penambahan $added tugas" else "daftar tugas"
            }
            if (updatedMeeting.participants != previous.meeting.participants ||
                updatedMeeting.agenda != previous.meeting.agenda ||
                updatedMeeting.openIssues != previous.meeting.openIssues
            ) {
                changedSections += "detail MoM"
            }
            return when {
                changedSections.isEmpty() -> "Tidak ada perubahan baru pada ringkasan."
                changedSections.size == 1 -> "Perubahan ${changedSections.first()} sudah diterapkan."
                changedSections.size == 2 -> "Perubahan ${changedSections[0]} & ${changedSections[1]} sudah diterapkan."
                else -> "Perubahan ${changedSections.take(2).joinToString(", ")} & lainnya sudah diterapkan."
            }
        }

        internal fun formatCompactTokens(tokens: Long): String = when {
            tokens >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", tokens / 1_000_000.0)
            tokens >= 1_000L -> String.format(java.util.Locale.US, "%.1fK", tokens / 1_000.0)
            else -> tokens.toString()
        }

        internal fun formatGeminiErrorDiagnosis(
            error: Throwable,
            modelId: String,
            usage: ModelLiveUsage,
            modelMeta: GeminiModelOption
        ): String {
            val apiError = error as? GeminiApiException
            val rawMessage = error.localizedMessage.orEmpty()
            val statusCode = apiError?.statusCode ?: Regex("""HTTP\s+(\d{3})""").find(rawMessage)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()

            val rpdPart = modelMeta.rpdLimit?.let { "${usage.requestsToday}/$it RPD" }
                ?: "${usage.requestsToday} req hari ini"
            val rpmPart = modelMeta.rpmLimit?.let { "${usage.requestsLastMinute}/$it RPM" }
                ?: "${usage.requestsLastMinute} req/mnt"
            val tpmPart = modelMeta.tpmLimit?.let {
                "${formatCompactTokens(usage.tokensLastMinute)}/${modelMeta.tpmLimitLabel}"
            } ?: "${formatCompactTokens(usage.tokensLastMinute)} tok/mnt"
            val usageSummary = "Pemakaian lokal ($modelId): $rpdPart | $rpmPart | $tpmPart."

            return when {
                statusCode == 429 || rawMessage.contains("rate limit", ignoreCase = true) ||
                    rawMessage.contains("quota", ignoreCase = true) -> {
                    val rpdExceeded = modelMeta.rpdLimit != null && usage.requestsToday >= modelMeta.rpdLimit
                    val rpmExceeded = modelMeta.rpmLimit != null && usage.requestsLastMinute >= modelMeta.rpmLimit
                    val tpmExceeded = modelMeta.tpmLimit != null && usage.tokensLastMinute >= modelMeta.tpmLimit
                    val retrySec = Regex("""retry\s+in\s+(\d+(?:\.\d+)?)s""", RegexOption.IGNORE_CASE)
                        .find(rawMessage)?.groupValues?.getOrNull(1)?.toDoubleOrNull()?.toInt()
                    val waitHint = if (retrySec != null && retrySec > 0) " Coba lagi dalam ~$retrySec detik." else ""

                    val cause = when {
                        rpdExceeded -> "Kuota harian (RPD) model $modelId di perangkat ini sudah penuh. Ganti ke model lain di Pengaturan atau tunggu reset harian."
                        tpmExceeded -> "Batas token per menit (TPM) terlampaui karena ukuran transkrip/audio cukup panjang. Tunggu 1 menit lalu coba lagi."
                        rpmExceeded -> "Batas permintaan per menit (RPM) tercapai. Tunggu sekitar 1 menit lalu coba lagi."
                        else -> "Rate limit dari Google AI Studio (HTTP 429). Kemungkinan kuota juga terpakai dari perangkat lain, token request besar, atau batas burst Free Tier sedang aktif.$waitHint"
                    }
                    "$cause\n$usageSummary"
                }

                statusCode == 503 || rawMessage.contains("high demand", ignoreCase = true) ||
                    rawMessage.contains("overloaded", ignoreCase = true) -> {
                    "Server Google AI untuk model $modelId sedang padat (HTTP 503). Ini gangguan trafik sementara dari Google, bukan kuota Anda habis. Silakan coba lagi sebentar atau pindah sementara ke model lain di Pengaturan.\n$usageSummary"
                }

                statusCode == 401 || statusCode == 403 -> {
                    "API Key ditolak oleh Google AI Studio (HTTP $statusCode). Periksa kembali kunci API di Pengaturan."
                }

                statusCode == 404 -> {
                    "Model $modelId tidak ditemukan atau tidak tersedia di akun Anda (HTTP 404). Pilih model aktif lain di Pengaturan."
                }

                statusCode == 400 -> {
                    "Permintaan ditolak oleh Gemini (HTTP 400). Cek ukuran input atau format file. Detail: ${rawMessage.take(160)}"
                }

                error is java.net.SocketTimeoutException || error is java.net.UnknownHostException ||
                    error is java.io.IOException && statusCode == null -> {
                    "Koneksi ke server Gemini terputus atau timeout. Periksa jaringan internet lalu coba lagi."
                }

                else -> rawMessage.ifBlank { "Gagal menghubungi Gemini. Silakan coba lagi." }
            }
        }

        internal fun computeMinChunkSpacingMillis(rpmLimit: Int?): Long {
            if (rpmLimit == null || rpmLimit <= 0) return 2_500L
            return ((60_000L / rpmLimit) + 800L).coerceIn(2_000L, 13_500L)
        }

        internal fun parseRetryAfterMillis(message: String, attempt: Int): Long {
            val regex = Regex("""retry\s+in\s+(\d+(?:\.\d+)?)s""", RegexOption.IGNORE_CASE)
            val parsedSeconds = regex.find(message)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            if (parsedSeconds != null && parsedSeconds > 0.0) {
                return ((parsedSeconds * 1000.0).toLong() + 1_500L).coerceIn(4_000L, 65_000L)
            }
            return when (attempt) {
                1 -> 15_000L
                2 -> 30_000L
                else -> 45_000L
            }
        }

        internal fun startOfCurrentMonthMillis(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        internal fun startOfTodayMillis(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        internal fun isGenericMeetingTitle(title: String): Boolean {
            val normalized = title.trim().lowercase()
            return normalized.isEmpty() ||
                normalized == "rapat" ||
                normalized == "meeting" ||
                normalized.startsWith("rapat ") ||
                normalized.startsWith("meeting ")
        }

        fun formatTimestamp(millis: Long): String {
            val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            return if (hours > 0) {
                "%02d:%02d:%02d".format(hours, minutes, seconds)
            } else {
                "%02d:%02d".format(minutes, seconds)
            }
        }
    }
}

data class ModelLiveUsage(
    val requestsToday: Int = 0,
    val tokensToday: Long = 0L,
    val requestsLastMinute: Int = 0,
    val tokensLastMinute: Long = 0L
)

object SummaryMarkdownFormatter {
    fun format(details: MeetingWithDetails): String = buildString {
        appendLine("# MoM: ${details.meeting.title}")
        if (details.meeting.projectTag.isNotBlank()) {
            appendLine("- **Proyek / Project:** ${details.meeting.projectTag}")
        }
        if (details.meeting.location.isNotBlank()) {
            appendLine("- **Lokasi / Tempat:** ${details.meeting.location}")
        }
        appendLine("- **Durasi / Duration:** ${MeetingRepository.formatTimestamp(details.meeting.durationMillis)}")
        if (details.photos.isNotEmpty()) {
            appendLine("- **Dokumentasi Foto:** ${details.photos.size} foto")
        }
        if (details.meeting.participants.isNotEmpty()) {
            appendLine("- **Peserta / Participants:** ${details.meeting.participants.joinToString(", ")}")
        }
        appendLine()
        if (details.meeting.agenda.isNotEmpty()) {
            appendLine("## Agenda")
            details.meeting.agenda.forEachIndexed { idx, item ->
                appendLine("${idx + 1}. $item")
            }
            appendLine()
        }
        if (details.meeting.overview.isNotBlank()) {
            appendLine("## Ikhtisar / Overview")
            appendLine(details.meeting.overview)
            appendLine()
        }
        if (details.meeting.discussionTopics.isNotEmpty()) {
            appendLine("## Pembahasan per Topik / Discussion Points")
            details.meeting.discussionTopics.forEachIndexed { idx, topic ->
                appendLine("### ${idx + 1}. ${topic.topic}")
                if (topic.summary.isNotBlank()) appendLine(topic.summary)
                if (topic.outcome.isNotBlank()) appendLine("Kesimpulan / Outcome: ${topic.outcome}")
                appendLine()
            }
        }
        if (details.meeting.decisions.isNotEmpty()) {
            appendLine("## Keputusan Utama / Key Decisions")
            details.meeting.decisions.forEachIndexed { idx, decision ->
                appendLine("${idx + 1}. $decision")
            }
            appendLine()
        }
        if (details.actionItems.isNotEmpty()) {
            appendLine("## Action Items")
            appendLine("| Status | Tugas / Task | PIC | Tenggat / Due |")
            appendLine("| --- | --- | --- | --- |")
            details.actionItems.sortedBy { it.sortOrder }.forEach { item ->
                val mark = if (item.isCompleted) "Selesai" else "Terbuka"
                val owner = item.owner.ifBlank { "-" }
                val due = item.dueHint.ifBlank { "-" }
                appendLine("| $mark | ${item.description.replace("|", "/")} | $owner | $due |")
            }
            appendLine()
        }
        if (details.meeting.openIssues.isNotEmpty()) {
            appendLine("## Isu Terbuka / Parking Lot")
            details.meeting.openIssues.forEach { issue ->
                appendLine("- $issue")
            }
            appendLine()
        }
        if (details.bookmarks.isNotEmpty()) {
            appendLine("## Momen Ditandai / Bookmarks")
            details.bookmarks.sortedBy { it.offsetMillis }.forEach { bm ->
                val ts = MeetingRepository.formatTimestamp(bm.offsetMillis)
                appendLine("- [$ts] ${bm.note.ifBlank { "Marked moment" }}")
            }
        }
    }.trim()
}
