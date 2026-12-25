package com.atol.meetary.recording

import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class ChunkPlaybackState(
    val activeChunkId: String? = null,
    val isPlaying: Boolean = false,
    val positionMillis: Int = 0,
    val durationMillis: Int = 0
)

class ChunkAudioPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(ChunkPlaybackState())
    val state: StateFlow<ChunkPlaybackState> = _state.asStateFlow()

    fun togglePlayChunk(chunkId: String, filePath: String) {
        val current = _state.value
        if (current.activeChunkId == chunkId && mediaPlayer != null) {
            if (current.isPlaying) {
                runCatching { mediaPlayer?.pause() }
                _state.value = current.copy(isPlaying = false)
            } else {
                runCatching { mediaPlayer?.start() }
                _state.value = current.copy(isPlaying = true)
                startProgressLoop()
            }
            return
        }

        stop()
        val file = File(filePath)
        if (!file.exists() || file.length() == 0L) return

        val player = MediaPlayer()
        runCatching {
            player.setDataSource(file.absolutePath)
            player.prepare()
            player.setOnCompletionListener {
                stop()
            }
            player.start()
            mediaPlayer = player
            _state.value = ChunkPlaybackState(
                activeChunkId = chunkId,
                isPlaying = true,
                positionMillis = 0,
                durationMillis = player.duration.coerceAtLeast(1)
            )
            startProgressLoop()
        }.onFailure {
            runCatching { player.release() }
            stop()
        }
    }

    fun seekTo(chunkId: String, positionMillis: Int) {
        if (_state.value.activeChunkId != chunkId) return
        val player = mediaPlayer ?: return
        runCatching {
            player.seekTo(positionMillis.coerceIn(0, _state.value.durationMillis))
            _state.value = _state.value.copy(positionMillis = positionMillis)
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null
        _state.value = ChunkPlaybackState()
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                val pos = runCatching { player.currentPosition }.getOrDefault(0)
                val dur = runCatching { player.duration }.getOrDefault(_state.value.durationMillis)
                _state.value = _state.value.copy(
                    isPlaying = playing,
                    positionMillis = pos,
                    durationMillis = dur.coerceAtLeast(1)
                )
                if (!playing) break
                delay(200L)
            }
        }
    }
}
