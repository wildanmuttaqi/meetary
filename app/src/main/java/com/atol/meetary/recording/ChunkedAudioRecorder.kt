package com.atol.meetary.recording

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import kotlin.math.ln

class ChunkedAudioRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var isPaused: Boolean = false

    fun startSegment(meetingId: String, sequenceIndex: Int): File {
        releaseSafely()
        val dir = File(context.filesDir, "audio_chunks/$meetingId").apply { mkdirs() }
        val file = File(dir, "chunk_%03d.m4a".format(sequenceIndex))
        if (file.exists()) file.delete()

        val mediaRecorder = createMediaRecorder().apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioChannels(1)
            setAudioSamplingRate(16_000)
            setAudioEncodingBitRate(48_000)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }

        recorder = mediaRecorder
        currentFile = file
        isPaused = false
        return file
    }

    fun pause() {
        val active = recorder ?: return
        if (!isPaused) {
            runCatching { active.pause() }
            isPaused = true
        }
    }

    fun resume() {
        val active = recorder ?: return
        if (isPaused) {
            runCatching { active.resume() }
            isPaused = false
        }
    }

    fun readNormalizedAmplitude(): Float {
        val active = recorder ?: return 0f
        if (isPaused) return 0f
        val raw = runCatching { active.maxAmplitude }.getOrDefault(0)
        if (raw <= 0) return 0.04f
        val normalized = (ln(raw.toDouble() + 1.0) / ln(32768.0)).toFloat()
        return normalized.coerceIn(0.05f, 1.0f)
    }

    fun stopSegment(): File? {
        val file = currentFile
        val active = recorder
        recorder = null
        currentFile = null
        isPaused = false

        if (active != null) {
            runCatching { active.stop() }
            runCatching { active.reset() }
            runCatching { active.release() }
        }

        return if (file != null && file.exists() && file.length() > 256L) {
            file
        } else {
            runCatching { file?.delete() }
            null
        }
    }

    fun releaseSafely() {
        val active = recorder
        recorder = null
        currentFile = null
        isPaused = false
        if (active != null) {
            runCatching { active.stop() }
            runCatching { active.reset() }
            runCatching { active.release() }
        }
    }

    @Suppress("DEPRECATION")
    private fun createMediaRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }
    }
}
