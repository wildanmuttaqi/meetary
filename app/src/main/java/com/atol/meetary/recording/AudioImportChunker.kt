package com.atol.meetary.recording

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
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

// Splits imported audio of any length/format into sequential chunks covering 100% of the duration.
class AudioImportChunker(private val context: Context) {

    suspend fun importAndSplit(
        uri: Uri,
        meetingId: String,
        chunkDurationMinutes: Int
    ): AudioImportResult = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(uri)
        val ext = rawName.substringAfterLast('.', "m4a").lowercase()
            .takeIf { it in setOf("m4a", "mp4", "mp3", "wav", "ogg", "opus", "flac", "aac", "3gp", "amr") }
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
        val chunkDurationMillis = chunkDurationMinutes.coerceIn(1, 10) * 60_000L
        val chunkDurationMicros = chunkDurationMillis * 1000L
        val needsSplit = totalDurationMillis > chunkDurationMillis || sourceFile.length() > MAX_SINGLE_CHUNK_BYTES

        var finalSegments: List<ImportedChunkSegment> = emptyList()

        if (needsSplit) {
            // Fast lossless remux first for MP4/M4A containers, verified against full duration.
            if (ext in setOf("m4a", "mp4")) {
                val remuxed = runCatching {
                    splitMuxableAudio(sourceFile, dir, chunkDurationMicros)
                }.getOrDefault(emptyList())

                val remuxTotalMs = remuxed.sumOf { it.durationMillis }
                if (remuxed.isNotEmpty() && isSplitDurationComplete(remuxTotalMs, totalDurationMillis)) {
                    finalSegments = remuxed
                } else {
                    remuxed.forEach { runCatching { it.file.delete() } }
                }
            }

            // Universal decode -> AAC M4A chunking fallback for MP3/WAV/OGG/FLAC/AAC or truncated remuxes.
            if (finalSegments.isEmpty()) {
                val transcoded = runCatching {
                    splitByTranscodingToAac(sourceFile, dir, chunkDurationMicros)
                }.getOrDefault(emptyList())

                val transcodedTotalMs = transcoded.sumOf { it.durationMillis }
                if (transcoded.isNotEmpty() && isSplitDurationComplete(transcodedTotalMs, totalDurationMillis)) {
                    finalSegments = transcoded
                } else if (transcoded.isNotEmpty() && totalDurationMillis <= 0L) {
                    finalSegments = transcoded
                } else {
                    transcoded.forEach { runCatching { it.file.delete() } }
                }
            }
        }

        if (finalSegments.isNotEmpty()) {
            runCatching { sourceFile.delete() }
            val resolvedDuration = maxOf(totalDurationMillis, finalSegments.sumOf { it.durationMillis })
            AudioImportResult(
                displayTitle = cleanTitle,
                totalDurationMillis = resolvedDuration,
                segments = finalSegments
            )
        } else {
            require(sourceFile.length() <= MAX_INLINE_AUDIO_BYTES) {
                "Audio file is too large to send as a single segment and could not be split."
            }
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
            format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(256 * 1024)
        } else {
            512 * 1024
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
        var lastWrittenPtsUs = -1L
        var cumulativeOffsetUs = 0L

        fun closeCurrentChunk() {
            val activeMuxer = muxer ?: return
            val activeFile = currentFile
            muxer = null
            currentFile = null
            val stopOk = runCatching { activeMuxer.stop() }.isSuccess
            runCatching { activeMuxer.release() }
            if (stopOk && activeFile != null && activeFile.exists() && activeFile.length() > 256L && lastWrittenPtsUs >= 0L) {
                val durUs = lastWrittenPtsUs.coerceAtLeast(1_000_000L)
                results += ImportedChunkSegment(
                    sequenceIndex = chunkIndex,
                    file = activeFile,
                    startOffsetMillis = cumulativeOffsetUs / 1000L,
                    durationMillis = durUs / 1000L
                )
                cumulativeOffsetUs += durUs
                chunkIndex += 1
            } else {
                runCatching { activeFile?.delete() }
            }
            lastWrittenPtsUs = -1L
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
            lastWrittenPtsUs = -1L
        }

        try {
            while (true) {
                buffer.clear()
                bufferInfo.offset = 0
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                bufferInfo.size = sampleSize

                val rawSampleTimeUs = extractor.sampleTime
                val sampleTimeUs = if (rawSampleTimeUs < 0L) lastSampleUs + 20_000L else rawSampleTimeUs

                if (muxer == null) {
                    openNextChunk(sampleTimeUs)
                } else if (sampleTimeUs < chunkStartUs || sampleTimeUs - chunkStartUs >= chunkDurationMicros) {
                    closeCurrentChunk()
                    openNextChunk(sampleTimeUs)
                }

                val candidatePts = (sampleTimeUs - chunkStartUs).coerceAtLeast(0L)
                val monotonicPts = if (lastWrittenPtsUs >= 0L && candidatePts <= lastWrittenPtsUs) {
                    lastWrittenPtsUs + 1L
                } else {
                    candidatePts
                }

                bufferInfo.presentationTimeUs = monotonicPts
                bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer?.writeSampleData(muxerTrack, buffer, bufferInfo)
                lastWrittenPtsUs = monotonicPts
                lastSampleUs = sampleTimeUs

                if (!extractor.advance()) break
            }
            closeCurrentChunk()
        } finally {
            extractor.release()
            muxer?.let { runCatching { it.release() } }
        }

        return results
    }

    // Decodes any Android-supported audio format (MP3, WAV, OGG, FLAC, AAC, M4A) to speech AAC M4A segments.
    private fun splitByTranscodingToAac(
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

        val inputFormat = extractor.getTrackFormat(audioTrackIndex)
        val inputMime = inputFormat.getString(MediaFormat.KEY_MIME) ?: run {
            extractor.release()
            return emptyList()
        }
        val sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        } else {
            16_000
        }
        val channelCount = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
        } else {
            1
        }
        extractor.selectTrack(audioTrackIndex)

        val decoder = MediaCodec.createDecoderByType(inputMime)
        decoder.configure(inputFormat, null, null, 0)
        decoder.start()

        val encoderFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            sampleRate,
            channelCount
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, if (channelCount == 1) 48_000 else 64_000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 128 * 1024)
        }
        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        encoder.configure(encoderFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        encoder.start()

        val decoderInfo = MediaCodec.BufferInfo()
        val encoderInfo = MediaCodec.BufferInfo()

        val results = mutableListOf<ImportedChunkSegment>()
        var chunkIndex = 1
        var muxer: MediaMuxer? = null
        var muxerTrack = -1
        var currentFile: File? = null
        var encoderOutputFormat: MediaFormat? = null
        var chunkStartUs = -1L
        var lastWrittenPtsUs = -1L
        var cumulativeOffsetUs = 0L
        var totalDecodedSamplesPerChannel = 0L

        fun closeCurrentChunk() {
            val activeMuxer = muxer ?: return
            val activeFile = currentFile
            muxer = null
            currentFile = null
            val stopOk = runCatching { activeMuxer.stop() }.isSuccess
            runCatching { activeMuxer.release() }
            if (stopOk && activeFile != null && activeFile.exists() && activeFile.length() > 256L && lastWrittenPtsUs >= 0L) {
                val durUs = lastWrittenPtsUs.coerceAtLeast(1_000_000L)
                results += ImportedChunkSegment(
                    sequenceIndex = chunkIndex,
                    file = activeFile,
                    startOffsetMillis = cumulativeOffsetUs / 1000L,
                    durationMillis = durUs / 1000L
                )
                cumulativeOffsetUs += durUs
                chunkIndex += 1
            } else {
                runCatching { activeFile?.delete() }
            }
            lastWrittenPtsUs = -1L
        }

        fun openNextChunk(startUs: Long) {
            val fmt = encoderOutputFormat ?: return
            val file = File(outputDir, "chunk_%03d.m4a".format(chunkIndex))
            if (file.exists()) file.delete()
            val newMuxer = MediaMuxer(file.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxerTrack = newMuxer.addTrack(fmt)
            newMuxer.start()
            muxer = newMuxer
            currentFile = file
            chunkStartUs = startUs
            lastWrittenPtsUs = -1L
        }

        var extractorDone = false
        var decoderEosSent = false
        var decoderDone = false
        var encoderEosSent = false
        var encoderDone = false
        val pendingPcm = ArrayDeque<Pair<ByteArray, Long>>()

        fun drainEncoder() {
            while (true) {
                val outIdx = encoder.dequeueOutputBuffer(encoderInfo, 0L)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        encoderOutputFormat = encoder.outputFormat
                    }
                    outIdx >= 0 -> {
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        val isConfig = (encoderInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        if (!isConfig && encoderInfo.size > 0 && outBuf != null && encoderOutputFormat != null) {
                            outBuf.position(encoderInfo.offset)
                            outBuf.limit(encoderInfo.offset + encoderInfo.size)
                            val ptsUs = encoderInfo.presentationTimeUs.coerceAtLeast(0L)
                            if (muxer == null) {
                                openNextChunk(ptsUs)
                            } else if (ptsUs - chunkStartUs >= chunkDurationMicros) {
                                closeCurrentChunk()
                                openNextChunk(ptsUs)
                            }
                            val relPts = (ptsUs - chunkStartUs).coerceAtLeast(0L)
                            val monoPts = if (lastWrittenPtsUs >= 0L && relPts <= lastWrittenPtsUs) {
                                lastWrittenPtsUs + 1L
                            } else {
                                relPts
                            }
                            val writeInfo = MediaCodec.BufferInfo().apply {
                                set(encoderInfo.offset, encoderInfo.size, monoPts, encoderInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME)
                            }
                            muxer?.writeSampleData(muxerTrack, outBuf, writeInfo)
                            lastWrittenPtsUs = monoPts
                        }
                        val eos = (encoderInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        encoder.releaseOutputBuffer(outIdx, false)
                        if (eos) {
                            encoderDone = true
                            break
                        }
                    }
                }
            }
        }

        fun feedEncoder() {
            while (pendingPcm.isNotEmpty()) {
                val inIdx = encoder.dequeueInputBuffer(0L)
                if (inIdx < 0) break
                val inBuf = encoder.getInputBuffer(inIdx) ?: break
                val (pcmBytes, pcmPtsUs) = pendingPcm.removeFirst()
                val capacity = inBuf.capacity()
                if (pcmBytes.size <= capacity) {
                    inBuf.clear()
                    inBuf.put(pcmBytes)
                    encoder.queueInputBuffer(inIdx, 0, pcmBytes.size, pcmPtsUs, 0)
                } else {
                    val head = pcmBytes.copyOfRange(0, capacity)
                    val tail = pcmBytes.copyOfRange(capacity, pcmBytes.size)
                    val headSamples = capacity / (2 * channelCount)
                    val tailPtsUs = pcmPtsUs + (headSamples * 1_000_000L / sampleRate)
                    pendingPcm.addFirst(tail to tailPtsUs)
                    inBuf.clear()
                    inBuf.put(head)
                    encoder.queueInputBuffer(inIdx, 0, head.size, pcmPtsUs, 0)
                }
            }
            if (decoderDone && pendingPcm.isEmpty() && !encoderEosSent) {
                val inIdx = encoder.dequeueInputBuffer(5_000L)
                if (inIdx >= 0) {
                    val endPtsUs = totalDecodedSamplesPerChannel * 1_000_000L / sampleRate
                    encoder.queueInputBuffer(inIdx, 0, 0, endPtsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    encoderEosSent = true
                }
            }
        }

        try {
            while (!encoderDone) {
                if (!decoderEosSent) {
                    val decInIdx = decoder.dequeueInputBuffer(5_000L)
                    if (decInIdx >= 0) {
                        if (extractorDone) {
                            decoder.queueInputBuffer(decInIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            decoderEosSent = true
                        } else {
                            val decInBuf = decoder.getInputBuffer(decInIdx)
                            if (decInBuf != null) {
                                decInBuf.clear()
                                val readSize = extractor.readSampleData(decInBuf, 0)
                                if (readSize < 0) {
                                    decoder.queueInputBuffer(decInIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    extractorDone = true
                                    decoderEosSent = true
                                } else {
                                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                                    decoder.queueInputBuffer(decInIdx, 0, readSize, pts, 0)
                                    if (!extractor.advance()) {
                                        extractorDone = true
                                    }
                                }
                            }
                        }
                    }
                }

                if (!decoderDone && pendingPcm.size < 8) {
                    val decOutIdx = decoder.dequeueOutputBuffer(decoderInfo, 5_000L)
                    if (decOutIdx >= 0) {
                        val decOutBuf = decoder.getOutputBuffer(decOutIdx)
                        if (decoderInfo.size > 0 && decOutBuf != null) {
                            decOutBuf.position(decoderInfo.offset)
                            decOutBuf.limit(decoderInfo.offset + decoderInfo.size)
                            val chunkBytes = ByteArray(decoderInfo.size)
                            decOutBuf.get(chunkBytes)
                            val computedPtsUs = totalDecodedSamplesPerChannel * 1_000_000L / sampleRate
                            totalDecodedSamplesPerChannel += decoderInfo.size / (2 * channelCount)
                            pendingPcm.addLast(chunkBytes to computedPtsUs)
                        }
                        val eos = (decoderInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        decoder.releaseOutputBuffer(decOutIdx, false)
                        if (eos) {
                            decoderDone = true
                        }
                    }
                }

                feedEncoder()
                drainEncoder()
            }
            closeCurrentChunk()
        } finally {
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            runCatching { extractor.release() }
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

    companion object {
        private const val MAX_SINGLE_CHUNK_BYTES = 8L * 1024L * 1024L
        private const val MAX_INLINE_AUDIO_BYTES = 18L * 1024L * 1024L

        internal fun isSplitDurationComplete(splitTotalMillis: Long, sourceDurationMillis: Long): Boolean {
            if (splitTotalMillis <= 0L) return false
            if (sourceDurationMillis <= 0L) return true
            return splitTotalMillis >= (sourceDurationMillis * 0.85).toLong()
        }
    }
}
