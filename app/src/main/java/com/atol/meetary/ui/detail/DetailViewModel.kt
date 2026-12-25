package com.atol.meetary.ui.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.atol.meetary.AppContainer
import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.recording.ChunkPlaybackState
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data object NotFound : DetailUiState
    data class Ready(val details: MeetingWithDetails) : DetailUiState
}

sealed interface DetailNavEvent {
    data object Deleted : DetailNavEvent
    data class ShowMessage(val message: String) : DetailNavEvent
    data class SharePdfUri(val uri: Uri, val title: String) : DetailNavEvent
}

class DetailViewModel(
    private val meetingId: String,
    private val container: AppContainer
) : ViewModel() {

    private val navEventsChannel = Channel<DetailNavEvent>(Channel.BUFFERED)
    val navEvents = navEventsChannel.receiveAsFlow()

    private val _isAskingQuestion = MutableStateFlow(false)
    val isAskingQuestion: StateFlow<Boolean> = _isAskingQuestion.asStateFlow()

    private val _askError = MutableStateFlow<String?>(null)
    val askError: StateFlow<String?> = _askError.asStateFlow()

    private val _isApplyingAiEdit = MutableStateFlow(false)
    val isApplyingAiEdit: StateFlow<Boolean> = _isApplyingAiEdit.asStateFlow()

    private val _aiEditError = MutableStateFlow<String?>(null)
    val aiEditError: StateFlow<String?> = _aiEditError.asStateFlow()

    private val _isSavingPhoto = MutableStateFlow(false)
    val isSavingPhoto: StateFlow<Boolean> = _isSavingPhoto.asStateFlow()

    val playbackState: StateFlow<ChunkPlaybackState> = container.chunkAudioPlayer.state

    val uiState: StateFlow<DetailUiState> = container.repository
        .observeMeetingDetails(meetingId)
        .map { details ->
            if (details == null) DetailUiState.NotFound else DetailUiState.Ready(details)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DetailUiState.Loading
        )

    fun toggleActionItem(actionItemId: String, completed: Boolean) {
        viewModelScope.launch {
            container.repository.toggleActionItem(actionItemId, completed)
        }
    }

    fun addActionItem(description: String, owner: String, dueHint: String) {
        viewModelScope.launch {
            container.repository.addActionItem(meetingId, description, owner, dueHint)
        }
    }

    fun deleteActionItem(actionItemId: String) {
        viewModelScope.launch {
            container.repository.deleteActionItem(actionItemId)
        }
    }

    fun scheduleReminder(item: ActionItemEntity, meetingTitle: String, triggerAtMillis: Long) {
        viewModelScope.launch {
            container.repository.scheduleActionItemReminder(item, meetingTitle, triggerAtMillis)
        }
    }

    fun clearReminder(actionItemId: String) {
        viewModelScope.launch {
            container.repository.clearActionItemReminder(actionItemId)
        }
    }

    fun renameMeeting(newTitle: String) {
        viewModelScope.launch {
            container.repository.updateMeetingTitle(meetingId, newTitle)
        }
    }

    fun updateProjectTag(tag: String) {
        viewModelScope.launch {
            container.repository.updateMeetingProjectTag(meetingId, tag)
        }
    }

    fun updateLocation(location: String) {
        viewModelScope.launch {
            container.repository.updateMeetingLocation(meetingId, location)
        }
    }

    fun clearAiEditError() {
        _aiEditError.value = null
    }

    fun applyAiEdit(instruction: String, onSuccessClose: () -> Unit) {
        if (_isApplyingAiEdit.value || instruction.isBlank()) return
        viewModelScope.launch {
            _isApplyingAiEdit.value = true
            _aiEditError.value = null
            container.repository.applyAiEditToMeeting(meetingId, instruction)
                .onSuccess { changeSummary ->
                    onSuccessClose()
                    navEventsChannel.send(DetailNavEvent.ShowMessage(changeSummary))
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "AI edit failed"
                    _aiEditError.value = msg
                    navEventsChannel.send(DetailNavEvent.ShowMessage(msg))
                }
            _isApplyingAiEdit.value = false
        }
    }

    fun addPhotosFromUris(uris: List<Uri>, successMsg: String) {
        if (uris.isEmpty() || _isSavingPhoto.value) return
        viewModelScope.launch {
            _isSavingPhoto.value = true
            var added = 0
            var lastError: String? = null
            for (uri in uris) {
                container.repository.addMeetingPhotoFromUri(meetingId, uri)
                    .onSuccess { added += 1 }
                    .onFailure { err -> lastError = err.localizedMessage }
            }
            if (added > 0) {
                navEventsChannel.send(DetailNavEvent.ShowMessage(successMsg))
            } else if (lastError != null) {
                navEventsChannel.send(DetailNavEvent.ShowMessage(lastError))
            }
            _isSavingPhoto.value = false
        }
    }

    fun addPhotoFromCameraFile(tempFile: File, successMsg: String) {
        if (_isSavingPhoto.value) return
        viewModelScope.launch {
            _isSavingPhoto.value = true
            container.repository.addMeetingPhotoFromFile(meetingId, tempFile)
                .onSuccess { navEventsChannel.send(DetailNavEvent.ShowMessage(successMsg)) }
                .onFailure { err ->
                    navEventsChannel.send(DetailNavEvent.ShowMessage(err.localizedMessage ?: "Photo capture failed"))
                }
            _isSavingPhoto.value = false
        }
    }

    fun deletePhoto(photoId: String) {
        viewModelScope.launch {
            container.repository.deleteMeetingPhoto(photoId)
        }
    }

    fun updateOverview(overview: String) {
        viewModelScope.launch {
            container.repository.updateMeetingOverview(meetingId, overview)
        }
    }

    fun updateDecisions(rawLines: String) {
        viewModelScope.launch {
            val list = rawLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
            container.repository.updateMeetingDecisions(meetingId, list)
        }
    }

    fun updateParticipants(rawInput: String) {
        viewModelScope.launch {
            val list = rawInput.split(Regex("[,\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            container.repository.updateMeetingParticipants(meetingId, list)
        }
    }

    fun updateAgenda(rawLines: String) {
        viewModelScope.launch {
            val list = rawLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
            container.repository.updateMeetingAgenda(meetingId, list)
        }
    }

    fun updateOpenIssues(rawLines: String) {
        viewModelScope.launch {
            val list = rawLines.lines().map { it.trim() }.filter { it.isNotEmpty() }
            container.repository.updateMeetingOpenIssues(meetingId, list)
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch {
            container.repository.deleteBookmark(bookmarkId)
        }
    }

    fun retryAllFailed() {
        viewModelScope.launch {
            container.repository.retryMeetingProcessing(meetingId)
        }
    }

    fun retryChunk(chunkId: String) {
        viewModelScope.launch {
            container.repository.retrySingleChunk(chunkId)
        }
    }

    fun regenerateSummary(template: MeetingTemplate? = null) {
        viewModelScope.launch {
            container.repository.regenerateSummary(meetingId, template)
        }
    }

    fun clearAskError() {
        _askError.value = null
    }

    fun askQuestion(question: String, onSuccess: () -> Unit = {}) {
        if (_isAskingQuestion.value || question.isBlank()) return
        viewModelScope.launch {
            _isAskingQuestion.value = true
            _askError.value = null
            container.repository.askMeetingQuestion(meetingId, question)
                .onSuccess {
                    onSuccess()
                }
                .onFailure { error ->
                    _askError.value = error.localizedMessage ?: "Failed to answer question"
                }
            _isAskingQuestion.value = false
        }
    }

    fun togglePlayChunk(chunkId: String, filePath: String) {
        container.chunkAudioPlayer.togglePlayChunk(chunkId, filePath)
    }

    fun stopAudioPlayback() {
        container.chunkAudioPlayer.stop()
    }

    // Fetch directly from Room by ID so SAF return never races with WhileSubscribed state teardown.
    fun exportMarkdown(uri: Uri, successMsg: String) {
        viewModelScope.launch {
            runCatching { container.repository.exportMarkdownById(uri, meetingId) }
                .onSuccess { navEventsChannel.send(DetailNavEvent.ShowMessage(successMsg)) }
                .onFailure { err ->
                    navEventsChannel.send(DetailNavEvent.ShowMessage(err.localizedMessage ?: "Export failed"))
                }
        }
    }

    fun exportPdf(uri: Uri, successMsg: String) {
        viewModelScope.launch {
            runCatching { container.repository.exportEditorialPdfById(uri, meetingId) }
                .onSuccess { navEventsChannel.send(DetailNavEvent.ShowMessage(successMsg)) }
                .onFailure { err ->
                    navEventsChannel.send(DetailNavEvent.ShowMessage(err.localizedMessage ?: "PDF export failed"))
                }
        }
    }

    fun sharePdfDirectly() {
        viewModelScope.launch {
            runCatching {
                val details = container.repository.getMeetingDetails(meetingId) ?: error("Meeting not found")
                val exported = container.repository.createShareableMomPdfUri(meetingId)
                exported to details.meeting.title
            }.onSuccess { (exported, title) ->
                if (exported.savedToPublicDownloads) {
                    navEventsChannel.send(
                        DetailNavEvent.ShowMessage("PDF disimpan di Downloads/Meetary/${exported.fileName}")
                    )
                }
                navEventsChannel.send(DetailNavEvent.SharePdfUri(exported.uri, title))
            }.onFailure { err ->
                navEventsChannel.send(DetailNavEvent.ShowMessage(err.localizedMessage ?: "PDF share failed"))
            }
        }
    }

    fun deleteMeeting() {
        viewModelScope.launch {
            container.chunkAudioPlayer.stop()
            container.repository.deleteMeeting(meetingId)
            navEventsChannel.send(DetailNavEvent.Deleted)
        }
    }

    fun formatShareText(details: MeetingWithDetails): String =
        container.repository.formatMeetingAsMarkdown(details)

    override fun onCleared() {
        container.chunkAudioPlayer.stop()
        super.onCleared()
    }

    class Factory(
        private val meetingId: String,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DetailViewModel(meetingId, container) as T
    }
}
