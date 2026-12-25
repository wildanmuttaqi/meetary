package com.atol.meetary.ui.projects

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.atol.meetary.AppContainer
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.MeetingListItem
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.ProjectEntity
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProjectDetailUiState {
    data object Loading : ProjectDetailUiState
    data object NotFound : ProjectDetailUiState
    data class Ready(
        val project: ProjectEntity,
        val meetings: List<MeetingListItem>,
        val documents: List<DocumentBreakdownEntity>,
        val isImportingAudio: Boolean,
        val isAnalyzingDocument: Boolean,
        val defaultTemplate: MeetingTemplate = MeetingTemplate.GENERAL
    ) : ProjectDetailUiState
}

sealed interface ProjectDetailEvent {
    data object Deleted : ProjectDetailEvent
    data class OpenMeeting(val meetingId: String) : ProjectDetailEvent
    data class OpenDocument(val docId: String) : ProjectDetailEvent
    data class ShowMessage(val message: String) : ProjectDetailEvent
}

class ProjectDetailViewModel(
    private val projectId: String,
    private val container: AppContainer
) : ViewModel() {

    private val isImportingAudio = MutableStateFlow(false)
    private val isAnalyzingDocument = MutableStateFlow(false)
    private val eventsChannel = Channel<ProjectDetailEvent>(Channel.BUFFERED)
    val events = eventsChannel.receiveAsFlow()

    val uiState: StateFlow<ProjectDetailUiState> = combine(
        container.repository.observeProject(projectId),
        container.repository.observeMeetingsForProject(projectId),
        container.repository.observeDocumentBreakdownsForProject(projectId),
        combine(isImportingAudio, isAnalyzingDocument) { a, d -> a to d },
        container.settingsStore.settingsFlow
    ) { project, meetings, documents, (importingAudio, analyzingDoc), settings ->
        if (project == null) {
            ProjectDetailUiState.NotFound
        } else {
            ProjectDetailUiState.Ready(
                project = project,
                meetings = meetings,
                documents = documents,
                isImportingAudio = importingAudio,
                isAnalyzingDocument = analyzingDoc,
                defaultTemplate = settings.defaultTemplate
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProjectDetailUiState.Loading
    )

    fun updateProject(name: String, description: String) {
        viewModelScope.launch {
            container.repository.updateProject(projectId, name, description)
        }
    }

    fun deleteProject() {
        viewModelScope.launch {
            container.repository.deleteProject(projectId)
            eventsChannel.send(ProjectDetailEvent.Deleted)
        }
    }

    fun deleteMeetingsBatch(ids: Set<String>, deletedMessage: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.repository.deleteMeetings(ids)
            eventsChannel.send(ProjectDetailEvent.ShowMessage(deletedMessage))
        }
    }

    fun deleteDocumentsBatch(ids: Set<String>, deletedMessage: String) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            container.repository.deleteDocumentBreakdowns(ids)
            eventsChannel.send(ProjectDetailEvent.ShowMessage(deletedMessage))
        }
    }

    fun importAudioIntoProject(uri: Uri, template: MeetingTemplate? = null) {
        if (isImportingAudio.value) return
        viewModelScope.launch {
            isImportingAudio.value = true
            runCatching {
                container.repository.importExternalAudio(
                    uri = uri,
                    projectId = projectId,
                    template = template
                )
            }.onSuccess { meetingId ->
                eventsChannel.send(ProjectDetailEvent.OpenMeeting(meetingId))
            }.onFailure { err ->
                eventsChannel.send(ProjectDetailEvent.ShowMessage(err.localizedMessage ?: "Audio import failed"))
            }
            isImportingAudio.value = false
        }
    }

    fun breakdownDocumentUri(uri: Uri) {
        if (isAnalyzingDocument.value) return
        viewModelScope.launch {
            isAnalyzingDocument.value = true
            runCatching {
                container.repository.breakdownDocumentFromUri(uri = uri, projectId = projectId)
            }.onSuccess { docId ->
                eventsChannel.send(ProjectDetailEvent.OpenDocument(docId))
            }.onFailure { err ->
                eventsChannel.send(ProjectDetailEvent.ShowMessage(err.localizedMessage ?: "Document breakdown failed"))
            }
            isAnalyzingDocument.value = false
        }
    }

    fun breakdownPastedText(title: String, rawText: String) {
        if (isAnalyzingDocument.value || rawText.isBlank()) return
        viewModelScope.launch {
            isAnalyzingDocument.value = true
            runCatching {
                container.repository.breakdownPastedDocument(title, rawText, projectId = projectId)
            }.onSuccess { docId ->
                eventsChannel.send(ProjectDetailEvent.OpenDocument(docId))
            }.onFailure { err ->
                eventsChannel.send(ProjectDetailEvent.ShowMessage(err.localizedMessage ?: "Document breakdown failed"))
            }
            isAnalyzingDocument.value = false
        }
    }

    class Factory(
        private val projectId: String,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProjectDetailViewModel(projectId, container) as T
    }
}
