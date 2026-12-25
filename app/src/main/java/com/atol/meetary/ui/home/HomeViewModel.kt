package com.atol.meetary.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.atol.meetary.AppContainer
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.MeetingListItem
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.ProjectListItem
import com.atol.meetary.data.local.ThemePreference
import com.atol.meetary.recording.RecordingSessionState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val meetings: List<MeetingListItem> = emptyList(),
    val filteredMeetings: List<MeetingListItem> = emptyList(),
    val documents: List<DocumentBreakdownEntity> = emptyList(),
    val filteredDocuments: List<DocumentBreakdownEntity> = emptyList(),
    val projects: List<ProjectListItem> = emptyList(),
    val projectTags: List<String> = emptyList(),
    val selectedTag: String = "",
    val searchQuery: String = "",
    val documentSearchQuery: String = "",
    val openTasksCount: Int = 0,
    val hasApiKey: Boolean = false,
    val isImportingAudio: Boolean = false,
    val isAnalyzingDocument: Boolean = false,
    val recordingState: RecordingSessionState = RecordingSessionState(),
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val defaultTemplate: MeetingTemplate = MeetingTemplate.GENERAL
)

sealed interface HomeNavEvent {
    data class OpenImportedMeeting(val meetingId: String) : HomeNavEvent
    data class OpenDocumentBreakdown(val docId: String) : HomeNavEvent
    data class OpenProject(val projectId: String) : HomeNavEvent
    data class ShowMessage(val message: String) : HomeNavEvent
}

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val documentSearchQuery = MutableStateFlow("")
    private val selectedTag = MutableStateFlow("")
    private val isImportingAudio = MutableStateFlow(false)
    private val isAnalyzingDocument = MutableStateFlow(false)
    private val eventsChannel = Channel<HomeNavEvent>(Channel.BUFFERED)
    val events = eventsChannel.receiveAsFlow()

    private val queryStateFlow = combine(searchQuery, documentSearchQuery, selectedTag) { mq, dq, tag ->
        Triple(mq, dq, tag)
    }

    private val filterFlow = combine(
        queryStateFlow,
        isImportingAudio,
        container.sharedImportController.isProcessingShare,
        isAnalyzingDocument
    ) { (q, dq, tag), importingAudio, sharingMedia, analyzingDoc ->
        HomeFilterSnapshot(q, dq, tag, importingAudio || sharingMedia, analyzingDoc)
    }

    private val metaFlow = combine(
        container.repository.observeProjectTags(),
        container.repository.observeOpenActionCount(),
        container.apiKeyVault.hasApiKey,
        container.recordingController.state,
        container.settingsStore.settingsFlow
    ) { tags, openCount, hasKey, recording, settings ->
        HomeMetaSnapshot(tags, openCount, hasKey, recording, settings.themePreference, settings.defaultTemplate)
    }

    private val workspaceDataFlow = combine(
        container.repository.observeMeetings(),
        container.repository.observeAllDocumentBreakdowns(),
        container.repository.observeProjects()
    ) { meetings, docs, projects ->
        Triple(meetings, docs, projects)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        workspaceDataFlow,
        filterFlow,
        metaFlow
    ) { (meetings, docs, projects), filter, meta ->
        val normalized = filter.query.trim().lowercase()
        val filtered = meetings.filter { item ->
            val tagMatch = filter.selectedTag.isEmpty() || item.meeting.projectTag.equals(filter.selectedTag, ignoreCase = true)
            val queryMatch = normalized.isEmpty() ||
                item.meeting.title.lowercase().contains(normalized) ||
                item.meeting.overview.lowercase().contains(normalized) ||
                item.meeting.projectTag.lowercase().contains(normalized) ||
                item.meeting.location.lowercase().contains(normalized) ||
                item.meeting.decisions.any { it.lowercase().contains(normalized) }
            tagMatch && queryMatch
        }
        val normalizedDoc = filter.documentQuery.trim().lowercase()
        val filteredDocs = docs.filter { doc ->
            normalizedDoc.isEmpty() ||
                doc.title.lowercase().contains(normalizedDoc) ||
                doc.sourceFileName.lowercase().contains(normalizedDoc) ||
                doc.documentSummary.lowercase().contains(normalizedDoc)
        }
        HomeUiState(
            isLoading = false,
            meetings = meetings,
            filteredMeetings = filtered,
            documents = docs,
            filteredDocuments = filteredDocs,
            projects = projects,
            projectTags = meta.projectTags,
            selectedTag = filter.selectedTag,
            searchQuery = filter.query,
            documentSearchQuery = filter.documentQuery,
            openTasksCount = meta.openTasksCount,
            hasApiKey = meta.hasApiKey,
            isImportingAudio = filter.isImportingAudio,
            isAnalyzingDocument = filter.isAnalyzingDocument,
            recordingState = meta.recordingState,
            themePreference = meta.themePreference,
            defaultTemplate = meta.defaultTemplate
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
    }

    fun onDocumentSearchQueryChanged(query: String) {
        documentSearchQuery.value = query
    }

    fun onSelectProjectTag(tag: String) {
        selectedTag.value = if (selectedTag.value == tag) "" else tag
    }

    fun clearFilters() {
        searchQuery.value = ""
        selectedTag.value = ""
    }

    fun importAudioFile(uri: Uri, template: MeetingTemplate? = null) {
        if (isImportingAudio.value) return
        viewModelScope.launch {
            isImportingAudio.value = true
            runCatching {
                container.repository.importExternalAudio(
                    uri = uri,
                    projectTag = selectedTag.value,
                    template = template
                )
            }.onSuccess { meetingId ->
                eventsChannel.send(HomeNavEvent.OpenImportedMeeting(meetingId))
            }.onFailure { error ->
                eventsChannel.send(
                    HomeNavEvent.ShowMessage(error.localizedMessage ?: "Audio import failed")
                )
            }
            isImportingAudio.value = false
        }
    }

    fun breakdownDocumentUri(uri: Uri) {
        if (isAnalyzingDocument.value) return
        viewModelScope.launch {
            isAnalyzingDocument.value = true
            runCatching {
                container.repository.breakdownDocumentFromUri(uri = uri, projectId = null)
            }.onSuccess { docId ->
                eventsChannel.send(HomeNavEvent.OpenDocumentBreakdown(docId))
            }.onFailure { err ->
                eventsChannel.send(
                    HomeNavEvent.ShowMessage(err.localizedMessage ?: "Document breakdown failed")
                )
            }
            isAnalyzingDocument.value = false
        }
    }

    fun breakdownPastedDocument(title: String, rawText: String) {
        if (isAnalyzingDocument.value || rawText.isBlank()) return
        viewModelScope.launch {
            isAnalyzingDocument.value = true
            runCatching {
                container.repository.breakdownPastedDocument(title, rawText, projectId = null)
            }.onSuccess { docId ->
                eventsChannel.send(HomeNavEvent.OpenDocumentBreakdown(docId))
            }.onFailure { err ->
                eventsChannel.send(
                    HomeNavEvent.ShowMessage(err.localizedMessage ?: "Document breakdown failed")
                )
            }
            isAnalyzingDocument.value = false
        }
    }

    fun createProject(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val created = container.repository.createProject(name, description)
            eventsChannel.send(HomeNavEvent.OpenProject(created.id))
        }
    }

    fun deleteMeetingsBatch(ids: Set<String>, deletedMessage: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.repository.deleteMeetings(ids)
            eventsChannel.send(HomeNavEvent.ShowMessage(deletedMessage))
        }
    }

    fun deleteDocumentsBatch(ids: Set<String>, deletedMessage: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.repository.deleteDocumentBreakdowns(ids)
            eventsChannel.send(HomeNavEvent.ShowMessage(deletedMessage))
        }
    }

    fun deleteProjectsBatch(ids: Set<String>, deletedMessage: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.repository.deleteProjects(ids)
            eventsChannel.send(HomeNavEvent.ShowMessage(deletedMessage))
        }
    }

    fun toggleLightDark(currentlyDark: Boolean) {
        viewModelScope.launch {
            val next = if (currentlyDark) ThemePreference.LIGHT else ThemePreference.DARK
            container.settingsStore.setThemePreference(next)
        }
    }

    private data class HomeFilterSnapshot(
        val query: String,
        val documentQuery: String,
        val selectedTag: String,
        val isImportingAudio: Boolean,
        val isAnalyzingDocument: Boolean
    )

    private data class HomeMetaSnapshot(
        val projectTags: List<String>,
        val openTasksCount: Int,
        val hasApiKey: Boolean,
        val recordingState: RecordingSessionState,
        val themePreference: ThemePreference,
        val defaultTemplate: MeetingTemplate
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(container) as T
    }
}
