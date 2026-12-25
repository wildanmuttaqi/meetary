package com.atol.meetary.export

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.data.repository.SummaryMarkdownFormatter
import com.atol.meetary.media.PhotoWatermarkManager
import com.atol.meetary.ui.components.MarkdownParser
import com.atol.meetary.ui.documents.MermaidFlowchartParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportedPdfResult(
    val uri: Uri,
    val fileName: String,
    val savedToPublicDownloads: Boolean
)

object EditorialExporter {

    private fun writeBytesSafelyToUri(context: Context, uri: Uri, bytes: ByteArray) {
        require(bytes.isNotEmpty()) { "Generated file is empty" }
        val outStream = runCatching { context.contentResolver.openOutputStream(uri, "w") }.getOrNull()
            ?: context.contentResolver.openOutputStream(uri)
            ?: error("Cannot open target file for writing")
        outStream.use { out ->
            out.write(bytes)
            out.flush()
            if (out is FileOutputStream) {
                runCatching { out.fd.sync() }
            }
        }
    }

    private fun renderPdfToBytes(renderBlock: (PdfDocument) -> Unit): ByteArray {
        val document = PdfDocument()
        val buffer = ByteArrayOutputStream()
        try {
            renderBlock(document)
            document.writeTo(buffer)
            buffer.flush()
        } finally {
            document.close()
        }
        val bytes = buffer.toByteArray()
        require(bytes.size > 32) { "PDF output is empty" }
        return bytes
    }

    // Saves a standalone PDF into public Downloads/Meetary (API 29+) so it stays readable even if Meetary is uninstalled.
    private fun savePdfToPublicDownloadsOrCache(
        context: Context,
        baseFileName: String,
        pdfBytes: ByteArray
    ): ExportedPdfResult {
        val fileName = if (baseFileName.endsWith(".pdf", ignoreCase = true)) baseFileName else "$baseFileName.pdf"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val timestampSuffix = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val uniqueName = "${fileName.removeSuffix(".pdf")}-$timestampSuffix.pdf"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Meetary")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val insertedUri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (insertedUri != null) {
                val writeResult = runCatching {
                    writeBytesSafelyToUri(context, insertedUri, pdfBytes)
                    val doneValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, doneValues, null, null)
                }
                if (writeResult.isSuccess) {
                    return ExportedPdfResult(
                        uri = insertedUri,
                        fileName = uniqueName,
                        savedToPublicDownloads = true
                    )
                } else {
                    runCatching { resolver.delete(insertedUri, null, null) }
                }
            }
        }

        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportsDir, fileName)
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        return ExportedPdfResult(
            uri = uri,
            fileName = fileName,
            savedToPublicDownloads = false
        )
    }

    suspend fun writeMarkdownToUri(
        context: Context,
        uri: Uri,
        details: MeetingWithDetails
    ) = withContext(Dispatchers.IO) {
        val markdown = SummaryMarkdownFormatter.format(details)
        writeBytesSafelyToUri(context, uri, markdown.toByteArray(Charsets.UTF_8))
    }

    suspend fun writeEditorialPdfToUri(
        context: Context,
        uri: Uri,
        details: MeetingWithDetails
    ) = withContext(Dispatchers.IO) {
        val pdfBytes = renderPdfToBytes { renderEditorialMomPdf(it, details) }
        writeBytesSafelyToUri(context, uri, pdfBytes)
    }

    suspend fun createShareableMomPdfUri(
        context: Context,
        details: MeetingWithDetails
    ): ExportedPdfResult = withContext(Dispatchers.IO) {
        val safeName = details.meeting.title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "meetary-mom" }
            .take(44)
        val pdfBytes = renderPdfToBytes { renderEditorialMomPdf(it, details) }
        savePdfToPublicDownloadsOrCache(context, "$safeName.pdf", pdfBytes)
    }

    suspend fun writeMindMapPdfToUri(
        context: Context,
        uri: Uri,
        breakdown: DocumentBreakdownEntity
    ) = withContext(Dispatchers.IO) {
        val pdfBytes = renderPdfToBytes { renderMindMapPdf(it, breakdown) }
        writeBytesSafelyToUri(context, uri, pdfBytes)
    }

    suspend fun createShareableMindMapPdfUri(
        context: Context,
        breakdown: DocumentBreakdownEntity
    ): ExportedPdfResult = withContext(Dispatchers.IO) {
        val safeName = breakdown.title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "meetary-mindmap" }
            .take(40)
        val pdfBytes = renderPdfToBytes { renderMindMapPdf(it, breakdown) }
        savePdfToPublicDownloadsOrCache(context, "$safeName-mindmap.pdf", pdfBytes)
    }

    fun formatMindMapAsMarkdown(breakdown: DocumentBreakdownEntity): String = buildString {
        appendLine("# Breakdown & Mind Map: ${breakdown.title}")
        if (breakdown.sourceFileName.isNotBlank()) {
            appendLine("- **Sumber / Source:** ${breakdown.sourceFileName}")
        }
        appendLine()
        if (breakdown.documentSummary.isNotBlank()) {
            appendLine("## Ringkasan Dokumen")
            appendLine(breakdown.documentSummary)
            appendLine()
        }
        if (breakdown.workflowMermaid.isNotBlank()) {
            appendLine("## Diagram Alur (Mermaid)")
            appendLine("```mermaid")
            appendLine(breakdown.workflowMermaid.trim())
            appendLine("```")
            appendLine()
        }
        if (breakdown.processSteps.isNotEmpty()) {
            appendLine("## Alur & Tahapan Utama")
            breakdown.processSteps.forEachIndexed { idx, step ->
                appendLine("${idx + 1}. $step")
            }
            appendLine()
        }
        appendLine("## Pohon Mind Map")
        appendMindMapOutline(this, breakdown.mindMapRoot, 0)
        appendLine()
        if (breakdown.brainstormItems.isNotEmpty()) {
            appendLine("## Pertanyaan & Ide Brainstorming")
            breakdown.brainstormItems.forEachIndexed { idx, item ->
                val tag = if (item.focusArea.isNotBlank()) " [${item.focusArea}]" else ""
                appendLine("${idx + 1}.$tag ${item.question}")
                if (item.purpose.isNotBlank()) {
                    appendLine("   - Maksud & Tujuan: ${item.purpose}")
                }
            }
            appendLine()
        } else if (breakdown.brainstormPrompts.isNotEmpty()) {
            appendLine("## Pertanyaan & Ide Brainstorming")
            breakdown.brainstormPrompts.forEach { prompt ->
                appendLine("- $prompt")
            }
            appendLine()
        }
        appendLine("## Mermaid Mindmap")
        appendLine("```mermaid")
        appendLine("mindmap")
        appendMermaidNodes(this, breakdown.mindMapRoot, 1)
        appendLine("```")
    }.trim()

    private fun appendMindMapOutline(sb: StringBuilder, node: MindMapNode, depth: Int) {
        if (node.label.isBlank()) return
        val indent = "  ".repeat(depth)
        val noteSuffix = if (node.note.isNotBlank()) ": ${node.note}" else ""
        sb.appendLine("$indent- ${node.label}$noteSuffix")
        node.children.forEach { child -> appendMindMapOutline(sb, child, depth + 1) }
    }

    private fun appendMermaidNodes(sb: StringBuilder, node: MindMapNode, depth: Int) {
        if (node.label.isBlank()) return
        val indent = "  ".repeat(depth)
        val safe = node.label.replace("\"", "'").replace("(", "").replace(")", "").replace("[", "").replace("]", "")
        if (depth == 1) {
            sb.appendLine("${indent}root(($safe))")
        } else {
            sb.appendLine("$indent$safe")
        }
        node.children.forEach { child -> appendMermaidNodes(sb, child, depth + 1) }
    }

    private fun renderEditorialMomPdf(document: PdfDocument, details: MeetingWithDetails) {
        val writer = EditorialPdfWriter(document)
        writer.drawMasthead(
            label = "MEETARY  |  MINUTES OF MEETING (MoM)",
            meta = buildString {
                append(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(details.meeting.createdAtMillis)))
                append("  |  Durasi Rapat: ")
                append(MeetingRepository.formatTimestamp(details.meeting.durationMillis))
                if (details.meeting.projectTag.isNotBlank()) {
                    append("  |  ")
                    append(details.meeting.projectTag)
                }
            },
            title = details.meeting.title
        )

        if (details.meeting.location.isNotBlank()) {
            writer.drawMutedLine("Lokasi / Tempat: ${details.meeting.location}")
        }
        if (details.meeting.participants.isNotEmpty()) {
            writer.drawMutedLine("Peserta / Participants: ${details.meeting.participants.joinToString(", ")}")
        }
        if (details.meeting.agenda.isNotEmpty()) {
            writer.drawMutedLine("Agenda: ${details.meeting.agenda.joinToString("  |  ")}")
        }
        writer.drawDivider()

        if (details.meeting.overview.isNotBlank()) {
            writer.drawSectionHeading("Ikhtisar / Overview")
            writer.drawParagraph(details.meeting.overview)
            writer.drawDivider()
        }

        if (details.meeting.discussionTopics.isNotEmpty()) {
            writer.drawSectionHeading("Pembahasan per Topik / Discussion Points")
            details.meeting.discussionTopics.forEachIndexed { idx, topic ->
                writer.drawSubheading("${idx + 1}. ${topic.topic}")
                if (topic.summary.isNotBlank()) writer.drawIndentedParagraph(topic.summary, 12f)
                if (topic.outcome.isNotBlank()) writer.drawIndentedMuted("Kesimpulan: ${topic.outcome}", 12f)
                writer.addSpacing(5f)
            }
            writer.drawDivider()
        }

        if (details.meeting.decisions.isNotEmpty()) {
            writer.drawSectionHeading("Keputusan Utama / Key Decisions")
            details.meeting.decisions.forEachIndexed { idx, decision ->
                writer.drawNumberedItem("%02d".format(idx + 1), decision)
            }
            writer.drawDivider()
        }

        if (details.actionItems.isNotEmpty()) {
            writer.drawSectionHeading("Action Items")
            details.actionItems.sortedBy { it.sortOrder }.forEach { item ->
                val box = if (item.isCompleted) "[x]" else "[ ]"
                val meta = listOf(item.owner, item.dueHint).filter { it.isNotBlank() }.joinToString(", ")
                val text = if (meta.isNotBlank()) "${item.description} ($meta)" else item.description
                writer.drawNumberedItem(box, text)
            }
        }

        if (details.meeting.openIssues.isNotEmpty()) {
            writer.drawDivider()
            writer.drawSectionHeading("Isu Terbuka / Parking Lot")
            details.meeting.openIssues.forEach { issue ->
                writer.drawParagraph("- $issue")
            }
        }

        if (details.bookmarks.isNotEmpty()) {
            writer.drawDivider()
            writer.drawSectionHeading("Momen Ditandai / Bookmarks")
            details.bookmarks.sortedBy { it.offsetMillis }.forEach { bm ->
                val ts = MeetingRepository.formatTimestamp(bm.offsetMillis)
                writer.drawNumberedItem(ts, bm.note.ifBlank { "Marked moment" }, prefixWidth = 46f)
            }
        }

        if (details.photos.isNotEmpty()) {
            writer.drawDivider()
            writer.drawSectionHeading("Dokumentasi Foto Rapat / Meeting Photos")
            details.photos.sortedBy { it.createdAtMillis }.forEachIndexed { idx, photo ->
                val file = File(photo.filePath)
                val watermarked = PhotoWatermarkManager.renderWatermarkedBitmap(
                    sourceFile = file,
                    title = details.meeting.title,
                    location = details.meeting.location,
                    createdAtMillis = details.meeting.createdAtMillis,
                    durationMillis = details.meeting.durationMillis,
                    maxDimension = 1400
                )
                if (watermarked != null) {
                    try {
                        writer.drawWatermarkedPhoto(watermarked, photo.caption.trim())
                    } finally {
                        watermarked.recycle()
                    }
                }
            }
        }

        writer.finish()
    }

    private fun renderMindMapPdf(document: PdfDocument, breakdown: DocumentBreakdownEntity) {
        val writer = EditorialPdfWriter(document)
        writer.drawMasthead(
            label = "MEETARY  |  DOCUMENT BREAKDOWN & MIND MAP",
            meta = buildString {
                append(SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(breakdown.createdAtMillis)))
                if (breakdown.sourceFileName.isNotBlank()) {
                    append("  |  ")
                    append(breakdown.sourceFileName)
                }
            },
            title = breakdown.title
        )
        writer.drawDivider()

        if (breakdown.documentSummary.isNotBlank()) {
            writer.drawSectionHeading("Ringkasan Dokumen / Overview")
            writer.drawParagraph(breakdown.documentSummary)
            writer.drawDivider()
        }

        val parsedFlow = if (breakdown.workflowMermaid.isNotBlank()) {
            MermaidFlowchartParser.parse(breakdown.workflowMermaid)
        } else {
            null
        }
        if (parsedFlow != null && parsedFlow.groups.isNotEmpty() && parsedFlow.nodes.isNotEmpty()) {
            writer.drawSectionHeading("Alur & SOP per Role / Workflow")
            parsedFlow.groups.forEach { group ->
                if (group.title.isNotBlank()) {
                    writer.drawSubheading(group.title)
                }
                group.nodeIds.forEachIndexed { idx, nodeId ->
                    val node = parsedFlow.nodes[nodeId] ?: return@forEachIndexed
                    writer.drawNumberedItem("%02d".format(idx + 1), node.label)
                }
                writer.addSpacing(6f)
            }
            writer.drawDivider()
        } else if (breakdown.processSteps.isNotEmpty()) {
            writer.drawSectionHeading("Alur & Tahapan Utama / Workflow Steps")
            breakdown.processSteps.forEachIndexed { idx, step ->
                writer.drawNumberedItem("%02d".format(idx + 1), step)
            }
            writer.drawDivider()
        }

        writer.drawSectionHeading("Struktur Mind Map")
        fun drawNode(node: MindMapNode, depth: Int) {
            if (node.label.isBlank()) return
            val indent = (depth * 14f).coerceAtMost(84f)
            val prefix = when (depth) {
                0 -> "[ROOT] "
                1 -> "-> "
                else -> "- "
            }
            val line = if (node.note.isNotBlank()) "$prefix${node.label}: ${node.note}" else "$prefix${node.label}"
            if (depth <= 1) {
                writer.drawIndentedSubheading(line, indent)
            } else {
                writer.drawIndentedParagraph(line, indent)
            }
            node.children.forEach { drawNode(it, depth + 1) }
        }
        drawNode(breakdown.mindMapRoot, 0)

        if (breakdown.brainstormItems.isNotEmpty()) {
            writer.drawDivider()
            writer.drawSectionHeading("Pertanyaan & Ide Brainstorming")
            breakdown.brainstormItems.forEachIndexed { idx, item ->
                val header = if (item.focusArea.isNotBlank()) {
                    "[${item.focusArea}] ${item.question}"
                } else {
                    item.question
                }
                writer.drawNumberedItem("%02d".format(idx + 1), header)
                if (item.purpose.isNotBlank()) {
                    writer.drawIndentedMuted("Maksud & Tujuan: ${item.purpose}", 26f)
                    writer.addSpacing(4f)
                }
            }
        } else if (breakdown.brainstormPrompts.isNotEmpty()) {
            writer.drawDivider()
            writer.drawSectionHeading("Pertanyaan & Ide Brainstorming")
            breakdown.brainstormPrompts.forEachIndexed { idx, item ->
                writer.drawNumberedItem("%02d".format(idx + 1), item)
            }
        }

        writer.finish()
    }
}

private class EditorialPdfWriter(private val document: PdfDocument) {
    private val pageWidth = 595
    private val pageHeight = 842
    private val marginX = 48f
    private val maxWidth = pageWidth - (marginX * 2f)
    private val bottomLimit = pageHeight - 54f

    private val bgPaint = Paint().apply { color = Color.parseColor("#F9F6F0"); style = Paint.Style.FILL }
    private val dotPaint = Paint().apply { color = Color.parseColor("#B83B2A"); style = Paint.Style.FILL; isAntiAlias = true }
    private val rulePaint = Paint().apply { color = Color.parseColor("#DBD3C6"); strokeWidth = 1f }
    private val brandPaint = Paint().apply {
        color = Color.parseColor("#57524C")
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textSize = 10.5f
        isAntiAlias = true
    }
    private val metaPaint = Paint().apply {
        color = Color.parseColor("#57524C")
        typeface = Typeface.MONOSPACE
        textSize = 9.5f
        isAntiAlias = true
    }
    private val titlePaint = Paint().apply {
        color = Color.parseColor("#1C1917")
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textSize = 21f
        isAntiAlias = true
    }
    private val headingPaint = Paint().apply {
        color = Color.parseColor("#1C1917")
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textSize = 14f
        isAntiAlias = true
    }
    private val subheadingPaint = Paint().apply {
        color = Color.parseColor("#2F4858")
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textSize = 11.2f
        isAntiAlias = true
    }
    private val bodyPaint = Paint().apply {
        color = Color.parseColor("#1C1917")
        typeface = Typeface.SANS_SERIF
        textSize = 10.8f
        isAntiAlias = true
    }
    private val mutedPaint = Paint().apply {
        color = Color.parseColor("#57524C")
        typeface = Typeface.SANS_SERIF
        textSize = 10.2f
        isAntiAlias = true
    }
    private val accentNumPaint = Paint().apply {
        color = Color.parseColor("#2F4858")
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textSize = 10f
        isAntiAlias = true
    }

    private var pageNumber = 1
    private var currentPage = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    private var canvas: Canvas = currentPage.canvas
    private var cursorY = 50f

    init {
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)
    }

    fun drawMasthead(label: String, meta: String, title: String) {
        canvas.drawCircle(marginX + 4f, cursorY - 4f, 4f, dotPaint)
        canvas.drawText(label, marginX + 14f, cursorY, brandPaint)
        cursorY += 18f
        canvas.drawText(meta, marginX, cursorY, metaPaint)
        cursorY += 26f
        drawWrappedLines(title, titlePaint, marginX, maxWidth, 26f)
        cursorY += 4f
    }

    fun drawMutedLine(text: String) {
        drawWrappedLines(text, mutedPaint, marginX, maxWidth, 14.5f)
        cursorY += 3f
    }

    fun drawSectionHeading(text: String) {
        ensureSpace(36f)
        canvas.drawText(text, marginX, cursorY, headingPaint)
        cursorY += 18f
    }

    fun drawSubheading(text: String) {
        ensureSpace(24f)
        drawWrappedLines(text, subheadingPaint, marginX, maxWidth, 15.5f)
    }

    fun drawIndentedSubheading(text: String, indent: Float) {
        ensureSpace(22f)
        drawWrappedLines(text, subheadingPaint, marginX + indent, maxWidth - indent, 15.5f)
    }

    fun drawParagraph(text: String) {
        drawWrappedLines(text, bodyPaint, marginX, maxWidth, 15.8f)
    }

    fun drawIndentedParagraph(text: String, indent: Float) {
        drawWrappedLines(text, bodyPaint, marginX + indent, maxWidth - indent, 15.5f)
    }

    fun drawIndentedMuted(text: String, indent: Float) {
        drawWrappedLines(text, mutedPaint, marginX + indent, maxWidth - indent, 14.5f)
    }

    fun drawNumberedItem(prefix: String, text: String, prefixWidth: Float = 26f) {
        ensureSpace(22f)
        canvas.drawText(prefix, marginX, cursorY, accentNumPaint)
        drawWrappedLines(text, bodyPaint, marginX + prefixWidth, maxWidth - prefixWidth, 15.5f)
        cursorY += 4f
    }

    fun drawDivider() {
        cursorY += 10f
        ensureSpace(22f)
        canvas.drawLine(marginX, cursorY, pageWidth - marginX, cursorY, rulePaint)
        cursorY += 20f
    }

    fun addSpacing(px: Float) {
        cursorY += px
    }

    fun drawWatermarkedPhoto(bitmap: Bitmap, caption: String) {
        val aspect = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1).toFloat()
        val maxImgHeight = 305f
        var drawW = maxWidth
        var drawH = drawW / aspect
        if (drawH > maxImgHeight) {
            drawH = maxImgHeight
            drawW = (drawH * aspect).coerceAtMost(maxWidth)
        }
        val captionHeight = if (caption.isNotBlank()) 20f else 8f
        ensureSpace(drawH + captionHeight + 16f)

        val left = marginX + ((maxWidth - drawW) / 2f)
        val top = cursorY
        val destRect = RectF(left, top, left + drawW, top + drawH)
        val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(bitmap, null, destRect, imgPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DBD3C6")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRect(destRect, borderPaint)

        cursorY += drawH + 14f
        if (caption.isNotBlank()) {
            drawWrappedLines(caption, mutedPaint, marginX, maxWidth, 14f)
            cursorY += 8f
        } else {
            cursorY += 8f
        }
    }

    fun finish() {
        document.finishPage(currentPage)
    }

    private fun startNewPage() {
        document.finishPage(currentPage)
        pageNumber += 1
        currentPage = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = currentPage.canvas
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)
        cursorY = 52f
    }

    private fun ensureSpace(neededHeight: Float) {
        if (cursorY + neededHeight > bottomLimit) {
            startNewPage()
        }
    }

    private fun drawWrappedLines(
        text: String,
        paint: Paint,
        startX: Float,
        availableWidth: Float,
        lineHeight: Float
    ) {
        val cleanedText = MarkdownParser.stripMarkdownToPlainText(text)
        val safeWidth = availableWidth.coerceAtLeast(80f)
        cleanedText.split("\n").forEach { paragraph ->
            if (paragraph.isBlank()) {
                cursorY += lineHeight * 0.5f
                return@forEach
            }
            val words = paragraph.trim().split(Regex("\\s+"))
            var line = StringBuilder()
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= safeWidth) {
                    line = StringBuilder(candidate)
                } else {
                    if (line.isNotEmpty()) {
                        ensureSpace(lineHeight)
                        canvas.drawText(line.toString(), startX, cursorY, paint)
                        cursorY += lineHeight
                    }
                    line = StringBuilder(word)
                }
            }
            if (line.isNotEmpty()) {
                ensureSpace(lineHeight)
                canvas.drawText(line.toString(), startX, cursorY, paint)
                cursorY += lineHeight
            }
        }
    }
}
