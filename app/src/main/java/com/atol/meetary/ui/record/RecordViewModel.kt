package com.atol.meetary.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.atol.meetary.AppContainer
import com.atol.meetary.data.local.AudioChunkEntity
import com.atol.meetary.data.local.MeetingBookmarkEntity
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.ProjectListItem
import com.atol.meetary.recording.RecordingSessionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecordUiState(
    val draftTitle: String = "",
    val draftLocation: String = "",
    val draftProjectTag: String = "",
    val selectedProjectId: String? = null,
    val projects: List<ProjectListItem> = emptyList(),
    val selectedTemplate: MeetingTemplate = MeetingTemplate.GENERAL,
    val session: RecordingSessionState = RecordingSessionState(),
    val chunks: List<AudioChunkEntity> = emptyList(),
    val bookmarks: List<MeetingBookmarkEntity> = emptyList(),
    val chunkMinutesSetting: Int = 2,
    val hasApiKey: Boolean = false
)

sealed interface RecordNavEvent {
    data class OpenCompletedMeeting(val meetingId: String) : RecordNavEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class RecordViewModel(
    private val container: AppContainer,
    initialProjectId: String? = null
) : ViewModel() {

    private val draftTitle = MutableStateFlow("")
    private val draftLocation = MutableStateFlow("")
    private val draftProjectTag = MutableStateFlow("")
    private val selectedProjectId = MutableStateFlow(initialProjectId)
    private val selectedTemplate = MutableStateFlow<MeetingTemplate?>(null)
    private val navEventsChannel = Channel<RecordNavEvent>(Channel.BUFFERED)
    val navEvents = navEventsChannel.receiveAsFlow()

    private val activeChunksFlow = container.recordingController.state.flatMapLatest { session ->
        val id = session.meetingId
        if (id != null) container.repository.observeChunks(id) else flowOf(emptyList())
    }

    private val activeBookmarksFlow = container.recordingController.state.flatMapLatest { session ->
        val id = session.meetingId
        if (id != null) container.repository.observeBookmarks(id) else flowOf(emptyList())
    }

    private val draftFlow = combine(
        combine(draftTitle, draftLocation, draftProjectTag) { t, loc, tag -> Triple(t, loc, tag) },
        selectedProjectId,
        selectedTemplate,
        container.repository.observeProjects()
    ) { (t, loc, tag), projId, tmpl, projects ->
        RecordDraftSnapshot(t, loc, tag, projId, tmpl, projects)
    }

    val uiState: StateFlow<RecordUiState> = combine(
        draftFlow,
        container.recordingController.state,
        activeChunksFlow,
        activeBookmarksFlow,
        combine(container.settingsStore.settingsFlow, container.apiKeyVault.hasApiKey) { s, k -> s to k }
    ) { draft, session, chunks, bookmarks, (settings, hasKey) ->
        RecordUiState(
            draftTitle = draft.title,
            draftLocation = draft.location,
            draftProjectTag = draft.tag,
            selectedProjectId = draft.projectId,
            projects = draft.projects,
            selectedTemplate = draft.template ?: settings.defaultTemplate,
            session = session,
            chunks = chunks,
            bookmarks = bookmarks,
            chunkMinutesSetting = settings.chunkDurationMinutes,
            hasApiKey = hasKey
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecordUiState(selectedProjectId = initialProjectId)
    )

    init {
        viewModelScope.launch {
            container.recordingController.state.collect { session ->
                val completedId = session.lastCompletedMeetingId
                if (!session.isActive && completedId != null) {
                    container.recordingController.clearLastCompletedMeeting()
                    navEventsChannel.send(RecordNavEvent.OpenCompletedMeeting(completedId))
                }
            }
        }
    }

    fun onDraftTitleChanged(value: String) {
        draftTitle.value = value
    }

    fun onDraftLocationChanged(value: String) {
        draftLocation.value = value
    }

    fun onDraftProjectTagChanged(value: String) {
        draftProjectTag.value = value
    }

    fun onProjectSelected(projectId: String?) {
        selectedProjectId.value = projectId
    }

    fun onTemplateSelected(template: MeetingTemplate) {
        selectedTemplate.value = template
    }

    fun startRecording() {
        container.recordingController.clearError()
        val state = uiState.value
        container.recordingController.startRecording(
            title = state.draftTitle,
            projectTag = state.draftProjectTag,
            template = state.selectedTemplate,
            projectId = state.selectedProjectId,
            location = state.draftLocation
        )
    }

    fun pauseRecording() = container.recordingController.pauseRecording()

    fun resumeRecording() = container.recordingController.resumeRecording()

    fun sendChunkNow() = container.recordingController.flushCurrentChunkNow()

    fun stopAndSummarize() = container.recordingController.stopAndSummarize()

    fun addBookmark(note: String) {
        val session = container.recordingController.state.value
        val meetingId = session.meetingId ?: return
        val offset = session.elapsedMillis
        viewModelScope.launch {
            container.repository.addBookmark(meetingId, offset, note)
        }
    }

    fun retryChunk(chunkId: String) {
        viewModelScope.launch {
            container.repository.retrySingleChunk(chunkId)
        }
    }

    private data class RecordDraftSnapshot(
        val title: String,
        val location: String,
        val tag: String,
        val projectId: String?,
        val template: MeetingTemplate?,
        val projects: List<ProjectListItem>
    )

    class Factory(
        private val container: AppContainer,
        private val initialProjectId: String? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            RecordViewModel(container, initialProjectId) as T
    }
}
