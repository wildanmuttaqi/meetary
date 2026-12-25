package com.atol.meetary.data.repository

import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface SharedImportEvent {
    data class OpenMeeting(val meetingId: String) : SharedImportEvent
    data class Error(val message: String) : SharedImportEvent
}

// Handles audio/video files shared into Meetary via Android's Share Sheet (ACTION_SEND).
class SharedImportController(
    private val repository: MeetingRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _isProcessingShare = MutableStateFlow(false)
    val isProcessingShare: StateFlow<Boolean> = _isProcessingShare.asStateFlow()

    private val eventsChannel = Channel<SharedImportEvent>(Channel.BUFFERED)
    val events = eventsChannel.receiveAsFlow()

    fun enqueueSharedMedia(uri: Uri) {
        scope.launch {
            _isProcessingShare.value = true
            runCatching {
                repository.importExternalAudio(uri = uri)
            }.onSuccess { meetingId ->
                eventsChannel.send(SharedImportEvent.OpenMeeting(meetingId))
            }.onFailure { err ->
                eventsChannel.send(
                    SharedImportEvent.Error(err.localizedMessage ?: "Gagal mengimpor rekaman yang dibagikan")
                )
            }
            _isProcessingShare.value = false
        }
    }
}
