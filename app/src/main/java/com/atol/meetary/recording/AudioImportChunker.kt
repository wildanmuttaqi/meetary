package com.atol.meetary.recording

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

data class ImportedChunkSegment(
    val sequenceIndex: Int,
    val file: File,
    val startOffsetMillis: Long,
    val durationMillis: Long
)

data class AudioImportResult(
    val displayTitle: String,
    val totalDurationMillis: Long,
    val segments: List<ImportedChunkSegment>
)

// Copies an imported audio document locally and splits AAC/MP4 containers by chunk interval.
class AudioImportChunker(private val context: Context) {

    suspend fun importAndSplit(
        uri: Uri,
        meetingId: String,
        chunkDurationMinutes: Int
    ): AudioImportResult = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(uri)
        val ext = rawName.substringAfterLast('.', "m4a").lowercase()
            .takeIf { it in setOf("m4a", "mp4", "mp3", "wav", "ogg", "flac", "aac") }
            ?: "m4a"
        val cleanTitle = rawName.substringBeforeLast('.').ifBlank { "Imported Audio" }

        val dir = File(context.filesDir, "audio_chunks/$meetingId").apply { mkdirs() }
        val sourceFile = File(dir, "source_import.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            sourceFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected audio file")

        val totalDurationMillis = readDurationMillis(sourceFile)
        val chunkDurationMicros = chunkDurationMinutes.coerceIn(1, 10) * 60_000_000L

        val splitSegments = runCatching {
            if (totalDurationMillis > chunkDurationMinutes * 60_000L && ext in setOf("m4a", "mp4")) {
                splitMuxableAudio(sourceFile, dir, chunkDurationMicros)
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (splitSegments.isNotEmpty()) {
            sourceFile.delete()
            AudioImportResult(
                displayTitle = cleanTitle,
                totalDurationMillis = totalDurationMillis,
                segments = splitSegments
            )
        } else {
            val singleChunk = File(dir, "chunk_001.$ext")
            if (singleChunk.exists()) singleChunk.delete()
            sourceFile.renameTo(singleChunk)
            AudioImportResult(
                displayTitle = cleanTitle,
                totalDurationMillis = totalDurationMillis,
                segments = listOf(
                    ImportedChunkSegment(
                        sequenceIndex = 1,
                        file = singleChunk,
                        startOffsetMillis = 0L,
                        durationMillis = totalDurationMillis
                    )
                )
            )
        }
    }

    private fun splitMuxableAudio(
        sourceFile: File,
        outputDir: File,
        chunkDurationMicros: Long
    ): List<ImportedChunkSegment> {
        val extractor = MediaExtractor()
        extractor.setDataSource(sourceFile.absolutePath)
        val audioTrackIndex = (0 until extractor.trackCount).firstOrNull { index ->
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            mime.startsWith("audio/")
        } ?: run {
            extractor.release()
            return emptyList()
        }

        val format = extractor.getTrackFormat(audioTrackIndex)
        extractor.selectTrack(audioTrackIndex)

        val bufferSize = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(128 * 1024)
        } else {
            256 * 1024
        }
        val buffer = ByteBuffer.allocate(bufferSize)
        val bufferInfo = MediaCodec.BufferInfo()

        val results = mutableListOf<ImportedChunkSegment>()
        var chunkIndex = 1
        var muxer: MediaMuxer? = null
        var muxerTrack = -1
        var currentFile: File? = null
        var chunkStartUs = -1L
        var lastSampleUs = 0L

        fun closeCurrentChunk() {
            val activeMuxer = muxer ?: return
            val activeFile = currentFile
            muxer = null
            currentFile = null
            runCatching { activeMuxer.stop() }
            runCatching { activeMuxer.release() }
            if (activeFile != null && activeFile.exists() && activeFile.length() > 256L && chunkStartUs >= 0L) {
                val durMs = ((lastSampleUs - chunkStartUs) / 1000L).coerceAtLeast(1000L)
                results += ImportedChunkSegment(
                    sequenceIndex = chunkIndex,
                    file = activeFile,
                    startOffsetMillis = chunkStartUs / 1000L,
                    durationMillis = durMs
                )
                chunkIndex += 1
            }
        }

        fun openNextChunk(startUs: Long) {
            val file = File(outputDir, "chunk_%03d.m4a".format(chunkIndex))
            if (file.exists()) file.delete()
            val newMuxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxerTrack = newMuxer.addTrack(format)
            newMuxer.start()
            muxer = newMuxer
            currentFile = file
            chunkStartUs = startUs
        }

        try {
            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (muxer == null) {
                    openNextChunk(sampleTimeUs)
                } else if (sampleTimeUs - chunkStartUs >= chunkDurationMicros) {
                    closeCurrentChunk()
                    openNextChunk(sampleTimeUs)
                }

                bufferInfo.presentationTimeUs = (sampleTimeUs - chunkStartUs).coerceAtLeast(0L)
                bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer?.writeSampleData(muxerTrack, buffer, bufferInfo)
                lastSampleUs = sampleTimeUs
                extractor.advance()
            }
            closeCurrentChunk()
        } finally {
            extractor.release()
            muxer?.let { runCatching { it.release() } }
        }

        return results
    }

    private fun readDurationMillis(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }.getOrDefault(0L).also {
            runCatching { retriever.release() }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx).orEmpty()
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "audio.m4a"
    }
}
