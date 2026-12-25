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
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ceil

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

// Splits imported audio of any duration/format into sequential chunks covering 100% of the file.
class AudioImportChunker(private val context: Context) {

    suspend fun importAndSplit(
        uri: Uri,
        meetingId: String,
        chunkDurationMinutes: Int
    ): AudioImportResult = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(uri)
        val mimeFromResolver = context.contentResolver.getType(uri).orEmpty().lowercase()
        val ext = resolveExtension(rawName, mimeFromResolver)
        val cleanTitle = rawName.substringBeforeLast('.').ifBlank { rawName.ifBlank { "Imported Audio" } }

        val dir = File(context.filesDir, "audio_chunks/$meetingId").apply { mkdirs() }
        val sourceFile = File(dir, "source_import.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            sourceFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected audio file")

        require(sourceFile.exists() && sourceFile.length() > 0L) { "Selected audio file is empty" }

        val totalDurationMillis = readDurationMillis(sourceFile)
        val chunkDurationSeconds = chunkDurationMinutes.coerceIn(1, 10) * 60
        val chunkDurationMillis = chunkDurationSeconds * 1000L
        val chunkDurationMicros = chunkDurationMillis * 1000L
        val expectedMinChunks = if (totalDurationMillis > chunkDurationMillis) {
            ceil(totalDurationMillis.toDouble() / chunkDurationMillis.toDouble()).toInt().coerceAtLeast(2)
        } else {
            1
        }
        val needsSplit = totalDurationMillis > chunkDurationMillis || sourceFile.length() > MAX_SINGLE_CHUNK_BYTES

        var finalSegments: List<ImportedChunkSegment> = emptyList()
        var lastSplitError: String? = null

        if (needsSplit) {
            // Tier 1: Fast lossless remux ONLY for clean AAC-in-MP4/M4A containers, verified against full duration.
            if (ext in setOf("m4a", "mp4")) {
                val remuxAttempt = runCatching {
                    splitAacMp4Lossless(sourceFile, dir, chunkDurationMicros)
                }
                val remuxed = remuxAttempt.getOrDefault(emptyList())
                val remuxTotalMs = remuxed.sumOf { it.durationMillis }
                if (remuxed.size >= expectedMinChunks && isSplitDurationComplete(remuxTotalMs, totalDurationMillis)) {
                    finalSegments = remuxed
                } else {
                    lastSplitError = remuxAttempt.exceptionOrNull()?.localizedMessage
                    remuxed.forEach { runCatching { it.file.delete() } }
                }
            }

            // Tier 2: Universal MediaCodec decode -> pure-Kotlin 16kHz mono WAV chunk writer (zero hardware encoder or muxer).
            if (finalSegments.isEmpty()) {
                val wavAttempt = runCatching {
                    splitByDecodingToWav16kMono(sourceFile, dir, chunkDurationSeconds)
                }
                val wavSegments = wavAttempt.getOrDefault(emptyList())
                val wavTotalMs = wavSegments.sumOf { it.durationMillis }
                if (wavSegments.isNotEmpty() && isSplitDurationComplete(wavTotalMs, totalDurationMillis)) {
                    finalSegments = wavSegments
                } else {
                    lastSplitError = wavAttempt.exceptionOrNull()?.localizedMessage ?: lastSplitError
                    wavSegments.forEach { runCatching { it.file.delete() } }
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
            // Never silently send a very long audio file (> 10 min) as 1 giant chunk that triggers LLM loops.
            if (totalDurationMillis > MAX_UNSPLIT_FALLBACK_DURATION_MS) {
                runCatching { sourceFile.delete() }
                error(
                    "Gagal memecah audio panjang (${totalDurationMillis / 60_000} menit) menjadi segmen" +
                        (lastSplitError?.let { ": $it" } ?: ".")
                )
            }
            require(sourceFile.length() <= MAX_INLINE_AUDIO_BYTES) {
                "File audio terlalu besar untuk dikirim tanpa pemecahan segmen."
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

    private fun splitAacMp4Lossless(
        sourceFile: File,
        outputDir: File,
        chunkDurationMicros: Long
    ): List<ImportedChunkSegment> {
        val extractor = MediaExtractor()
        extractor.setDataSource(sourceFile.absolutePath)
        val audioTrackIndex = (0 until extractor.trackCount).firstOrNull { index ->
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true)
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

    // Universal decoder -> 16kHz mono 16-bit WAV chunk writer (works on MP3, MP4, M4A, WebM, Opus, OGG, FLAC, WAV, AAC).
    private fun splitByDecodingToWav16kMono(
        sourceFile: File,
        outputDir: File,
        chunkDurationSeconds: Int
    ): List<ImportedChunkSegment> {
        val extractor = MediaExtractor()
        extractor.setDataSource(sourceFile.absolutePath)
        val audioTrackIndex = (0 until extractor.trackCount).firstOrNull { index ->
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            mime.startsWith("audio/")
        } ?: run {
            extractor.release()
            error("No audio track found inside file")
        }

        val inputFormat = extractor.getTrackFormat(audioTrackIndex)
        val inputMime = inputFormat.getString(MediaFormat.KEY_MIME) ?: run {
            extractor.release()
            error("Audio track MIME type is missing")
        }
        var currentSampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
        } else {
            44_100
        }
        var currentChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        } else {
            1
        }
        extractor.selectTrack(audioTrackIndex)

        val decoder = MediaCodec.createDecoderByType(inputMime)
        decoder.configure(inputFormat, null, null, 0)
        decoder.start()

        val targetSampleRate = TARGET_WAV_SAMPLE_RATE
        val maxSamplesPerChunk = targetSampleRate.toLong() * chunkDurationSeconds.toLong()

        val results = mutableListOf<ImportedChunkSegment>()
        var chunkIndex = 1
        var currentFile: File? = null
        var currentOut: BufferedOutputStream? = null
        var samplesInCurrentChunk = 0L
        var totalSamplesWritten = 0L
        var chunkStartSample = 0L
        var resamplePhase = 0.0

        fun openNextWavChunk() {
            val file = File(outputDir, "chunk_%03d.wav".format(chunkIndex))
            if (file.exists()) file.delete()
            val out = BufferedOutputStream(FileOutputStream(file), 32 * 1024)
            out.write(ByteArray(44))
            currentFile = file
            currentOut = out
            samplesInCurrentChunk = 0L
            chunkStartSample = totalSamplesWritten
        }

        fun closeCurrentWavChunk() {
            val out = currentOut ?: return
            val file = currentFile
            currentOut = null
            currentFile = null
            runCatching {
                out.flush()
                out.close()
            }
            if (file != null && file.exists() && samplesInCurrentChunk > 0L) {
                val dataBytes = samplesInCurrentChunk * 2L
                writeWavHeader(file, dataBytes, targetSampleRate, channels = 1)
                val startOffsetMs = (chunkStartSample * 1000L) / targetSampleRate
                val durMs = ((samplesInCurrentChunk * 1000L) / targetSampleRate).coerceAtLeast(1000L)
                results += ImportedChunkSegment(
                    sequenceIndex = chunkIndex,
                    file = file,
                    startOffsetMillis = startOffsetMs,
                    durationMillis = durMs
                )
                chunkIndex += 1
            } else {
                runCatching { file?.delete() }
            }
            samplesInCurrentChunk = 0L
        }

        val outSamplePair = ByteArray(2)
        fun appendMono16kSample(sample: Short) {
            if (currentOut == null) {
                openNextWavChunk()
            } else if (samplesInCurrentChunk >= maxSamplesPerChunk) {
                closeCurrentWavChunk()
                openNextWavChunk()
            }
            val s = sample.toInt()
            outSamplePair[0] = (s and 0xFF).toByte()
            outSamplePair[1] = ((s ushr 8) and 0xFF).toByte()
            currentOut?.write(outSamplePair)
            samplesInCurrentChunk += 1L
            totalSamplesWritten += 1L
        }

        val decoderInfo = MediaCodec.BufferInfo()
        var extractorDone = false
        var decoderEosSent = false
        var decoderDone = false

        try {
            while (!decoderDone) {
                if (!decoderEosSent) {
                    val inIdx = decoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        if (extractorDone) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            decoderEosSent = true
                        } else {
                            val inBuf = decoder.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val readSize = extractor.readSampleData(inBuf, 0)
                                if (readSize < 0) {
                                    decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    extractorDone = true
                                    decoderEosSent = true
                                } else {
                                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                                    decoder.queueInputBuffer(inIdx, 0, readSize, pts, 0)
                                    if (!extractor.advance()) {
                                        extractorDone = true
                                    }
                                }
                            }
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(decoderInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = decoder.outputFormat
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            currentSampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            currentChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (decoderInfo.size > 0 && outBuf != null) {
                            outBuf.position(decoderInfo.offset)
                            outBuf.limit(decoderInfo.offset + decoderInfo.size)
                            val pcmChunk = ByteArray(decoderInfo.size)
                            outBuf.get(pcmChunk)

                            val frameBytes = 2 * currentChannels
                            val frameCount = pcmChunk.size / frameBytes
                            val step = currentSampleRate.toDouble() / targetSampleRate.toDouble()

                            var idx = resamplePhase
                            while (idx < frameCount) {
                                val frameIndex = idx.toInt()
                                val baseByte = frameIndex * frameBytes
                                var sum = 0
                                for (ch in 0 until currentChannels) {
                                    val lo = pcmChunk[baseByte + ch * 2].toInt() and 0xFF
                                    val hi = pcmChunk[baseByte + ch * 2 + 1].toInt()
                                    val sampleVal = (hi shl 8) or lo
                                    sum += sampleVal
                                }
                                val monoSample = (sum / currentChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                                appendMono16kSample(monoSample)
                                idx += step
                            }
                            resamplePhase = idx - frameCount
                        }
                        val eos = (decoderInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        decoder.releaseOutputBuffer(outIdx, false)
                        if (eos) {
                            decoderDone = true
                        }
                    }
                }
            }
            closeCurrentWavChunk()
        } finally {
            runCatching { currentOut?.close() }
            runCatching { decoder.stop() }
            runCatching { decoder.release() }
            runCatching { extractor.release() }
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

    private fun resolveExtension(rawName: String, mime: String): String {
        val fromName = if (rawName.contains('.')) rawName.substringAfterLast('.').lowercase() else ""
        val allowed = setOf("m4a", "mp4", "mp3", "wav", "ogg", "opus", "webm", "flac", "aac", "3gp", "amr")
        if (fromName in allowed) return fromName
        return when {
            mime.contains("webm") -> "webm"
            mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
            mime.contains("wav") -> "wav"
            mime.contains("ogg") || mime.contains("opus") -> "ogg"
            mime.contains("flac") -> "flac"
            mime.contains("aac") -> "aac"
            mime.contains("3gpp") -> "3gp"
            else -> "m4a"
        }
    }

    companion object {
        private const val TARGET_WAV_SAMPLE_RATE = 16_000
        private const val MAX_SINGLE_CHUNK_BYTES = 8L * 1024L * 1024L
        private const val MAX_INLINE_AUDIO_BYTES = 18L * 1024L * 1024L
        private const val MAX_UNSPLIT_FALLBACK_DURATION_MS = 10L * 60_000L

        internal fun isSplitDurationComplete(splitTotalMillis: Long, sourceDurationMillis: Long): Boolean {
            if (splitTotalMillis <= 0L) return false
            if (sourceDurationMillis <= 0L) return true
            return splitTotalMillis >= (sourceDurationMillis * 0.85).toLong()
        }

        internal fun buildWavHeaderBytes(dataLength: Long, sampleRate: Int, channels: Int): ByteArray {
            val bitsPerSample = 16
            val byteRate = sampleRate.toLong() * channels.toLong() * (bitsPerSample / 8)
            val blockAlign = (channels * (bitsPerSample / 8)).toShort()
            val totalDataLen = (dataLength + 36L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val dataLenInt = dataLength.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

            return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(totalDataLen)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM fmt chunk size
                putShort(1) // PCM format
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate.toInt())
                putShort(blockAlign)
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataLenInt)
            }.array()
        }

        private fun writeWavHeader(file: File, dataLength: Long, sampleRate: Int, channels: Int) {
            val header = buildWavHeaderBytes(dataLength, sampleRate, channels)
            RandomAccessFile(file, "rw").use { raf ->
                raf.seek(0L)
                raf.write(header)
            }
        }
    }
}
