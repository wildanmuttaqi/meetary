package com.atol.meetary.recording

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.atol.meetary.data.local.MeetingTemplate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class RecordingSessionState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val meetingId: String? = null,
    val meetingTitle: String = "",
    val elapsedMillis: Long = 0L,
    val currentChunkIndex: Int = 1,
    val currentChunkElapsedMillis: Long = 0L,
    val chunkTargetMillis: Long = 120_000L,
    val amplitudeBars: List<Float> = List(28) { 0.08f },
    val errorMessage: String? = null,
    val lastCompletedMeetingId: String? = null
)

class RecordingController(private val appContext: Context) {

    private val _state = MutableStateFlow(RecordingSessionState())
    val state: StateFlow<RecordingSessionState> = _state.asStateFlow()

    fun startRecording(
        title: String,
        projectTag: String = "",
        template: MeetingTemplate = MeetingTemplate.GENERAL,
        projectId: String? = null,
        location: String = ""
    ) {
        val intent = Intent(appContext, MeetingRecordingService::class.java).apply {
            action = MeetingRecordingService.ACTION_START
            putExtra(MeetingRecordingService.EXTRA_MEETING_TITLE, title)
            putExtra(MeetingRecordingService.EXTRA_PROJECT_TAG, projectTag)
            putExtra(MeetingRecordingService.EXTRA_TEMPLATE, template.name)
            putExtra(MeetingRecordingService.EXTRA_LOCATION, location)
            if (projectId != null) {
                putExtra(MeetingRecordingService.EXTRA_PROJECT_ID, projectId)
            }
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun pauseRecording() {
        sendAction(MeetingRecordingService.ACTION_PAUSE)
    }

    fun resumeRecording() {
        sendAction(MeetingRecordingService.ACTION_RESUME)
    }

    fun flushCurrentChunkNow() {
        sendAction(MeetingRecordingService.ACTION_FLUSH_CHUNK)
    }

    fun stopAndSummarize() {
        sendAction(MeetingRecordingService.ACTION_STOP)
    }

    fun clearLastCompletedMeeting() {
        _state.update { it.copy(lastCompletedMeetingId = null) }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    internal fun updateState(transform: (RecordingSessionState) -> RecordingSessionState) {
        _state.update(transform)
    }

    private fun sendAction(action: String) {
        val intent = Intent(appContext, MeetingRecordingService::class.java).apply {
            this.action = action
        }
        appContext.startService(intent)
    }
}
