package com.atol.meetary.recording

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ImportedChunkSegment(
    val sequenceIndex: Int,
    val file: File,
    val startOffsetMillis: Long,
    val durationMillis: Long
)

data class AudioImportResult(
    val displayTitle: String,
    val totalDurationMillis: Long,
    val segments: List<ImportedChunkSegment>,
    val fallbackNote: String? = null
)

// Extracts and splits audio from any audio or screen-recording video URI into full-duration chunks.
class AudioImportChunker(private val context: Context) {

    suspend fun importAndSplit(
        uri: Uri,
        meetingId: String,
        chunkDurationMinutes: Int,
        onStatus: ((String) -> Unit)? = null
    ): AudioImportResult = withContext(Dispatchers.IO) {
        val rawName = resolveDisplayName(uri)
        val mimeFromResolver = context.contentResolver.getType(uri).orEmpty().lowercase()
        val ext = resolveExtension(rawName, mimeFromResolver)
        val isVideoSource = isVideoMimeOrExtension(mimeFromResolver, ext)
        val cleanTitle = rawName.substringBeforeLast('.').ifBlank {
            rawName.ifBlank { if (isVideoSource) "Rekaman Layar" else "Imported Audio" }
        }

        val dir = File(context.filesDir, "audio_chunks/$meetingId").apply { mkdirs() }
        val chunkDurationSeconds = chunkDurationMinutes.coerceIn(1, 10) * 60
        val chunkDurationMillis = chunkDurationSeconds * 1000L
        val chunkDurationMicros = chunkDurationMillis * 1000L

        // Try direct URI extraction first so huge screen-recording MP4s (100-500 MB) never copy video bytes to disk.
        val directDurationMs = readDurationMillisFromUri(uri)
        val directSizeBytes = resolveFileSizeBytes(uri)
        val directNeedsSplit = isVideoSource ||
            directDurationMs > chunkDurationMillis ||
            directSizeBytes > MAX_SINGLE_CHUNK_BYTES

        var finalSegments: List<ImportedChunkSegment> = emptyList()
        var lastSplitError: String? = null
        var hasAudioTrackDetected = true

        if (directNeedsSplit) {
            onStatus?.invoke(
                if (isVideoSource) {
                    "Mengekstrak audio dari rekaman layar $cleanTitle..."
                } else {
                    "Memecah audio $cleanTitle per $chunkDurationMinutes menit..."
                }
            )

            // Tier 1 (Direct URI): Lossless AAC extraction/remux directly from content:// URI (works for MP4/M4A screen recordings).
            val directRemux = runCatching {
                splitAacMp4Lossless(
                    configureExtractor = { it.setDataSource(context, uri, null) },
                    outputDir = dir,
                    chunkDurationMicros = chunkDurationMicros,
                    allowSingleSegmentForVideo = isVideoSource
                )
            }
            val directRemuxList = directRemux.getOrDefault(emptyList())
            val directRemuxTotalMs = directRemuxList.sumOf { it.durationMillis }
            val minExpected = if (isVideoSource && directDurationMs <= chunkDurationMillis) 1 else 2
            if (directRemuxList.size >= minExpected && isSplitDurationComplete(directRemuxTotalMs, directDurationMs)) {
                finalSegments = directRemuxList
            } else {
                val err = directRemux.exceptionOrNull()
                if (err is NoAudioTrackException) hasAudioTrackDetected = false
                lastSplitError = err?.localizedMessage
                directRemuxList.forEach { runCatching { it.file.delete() } }
            }

            // Tier 2 (Direct URI): Universal MediaCodec decode -> 16kHz mono WAV chunks directly from content:// URI.
            if (finalSegments.isEmpty() && hasAudioTrackDetected) {
                val directWav = runCatching {
                    splitByDecodingToWav16kMono(
                        configureExtractor = { it.setDataSource(context, uri, null) },
                        outputDir = dir,
                        chunkDurationSeconds = chunkDurationSeconds
                    )
                }
                val directWavList = directWav.getOrDefault(emptyList())
                val directWavTotalMs = directWavList.sumOf { it.durationMillis }
                if (directWavList.size >= minExpected && isSplitDurationComplete(directWavTotalMs, directDurationMs)) {
                    finalSegments = directWavList
                } else if (directWavList.size >= minExpected && directDurationMs <= 0L) {
                    finalSegments = directWavList
                } else {
                    val err = directWav.exceptionOrNull()
                    if (err is NoAudioTrackException) hasAudioTrackDetected = false
                    lastSplitError = err?.localizedMessage ?: lastSplitError
                    directWavList.forEach { runCatching { it.file.delete() } }
                }
            }
        }

        if (!hasAudioTrackDetected) {
            error("Video tidak memiliki track audio. Pastikan sumber suara di Screen Recorder aktif.")
        }

        if (finalSegments.isNotEmpty()) {
            val resolvedDuration = maxOf(directDurationMs, finalSegments.sumOf { it.durationMillis })
            return@withContext AudioImportResult(
                displayTitle = cleanTitle,
                totalDurationMillis = resolvedDuration,
                segments = finalSegments
            )
        }

        // Local copy fallback when direct content:// URI dataSource is unsupported by the document provider or for short audio.
        val sourceFile = File(dir, "source_import.$ext")
        onStatus?.invoke("Menyalin file $cleanTitle...")
        context.contentResolver.openInputStream(uri)?.use { input ->
            sourceFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: error("Tidak dapat membuka file audio atau video yang dipilih.")

        require(sourceFile.exists() && sourceFile.length() > 0L) { "File yang dipilih kosong." }

        val totalDurationMillis = maxOf(directDurationMs, readDurationMillisFromFile(sourceFile))
        val needsSplit = isVideoSource ||
            totalDurationMillis > chunkDurationMillis ||
            sourceFile.length() > MAX_SINGLE_CHUNK_BYTES

        if (needsSplit) {
            onStatus?.invoke(
                if (isVideoSource) {
                    "Mengekstrak audio dari video $cleanTitle..."
                } else {
                    "Memecah audio $cleanTitle per $chunkDurationMinutes menit..."
                }
            )

            // Tier 1 (Local File): Lossless AAC remux
            val remuxAttempt = runCatching {
                splitAacMp4Lossless(
                    configureExtractor = { it.setDataSource(sourceFile.absolutePath) },
                    outputDir = dir,
                    chunkDurationMicros = chunkDurationMicros,
                    allowSingleSegmentForVideo = isVideoSource
                )
            }
            val remuxed = remuxAttempt.getOrDefault(emptyList())
            val remuxTotalMs = remuxed.sumOf { it.durationMillis }
            val minExpected = if (isVideoSource && totalDurationMillis <= chunkDurationMillis) 1 else 2
            if (remuxed.size >= minExpected && isSplitDurationComplete(remuxTotalMs, totalDurationMillis)) {
                finalSegments = remuxed
            } else {
                val err = remuxAttempt.exceptionOrNull()
                if (err is NoAudioTrackException) {
                    runCatching { sourceFile.delete() }
                    error("Video tidak memiliki track audio. Pastikan sumber suara di Screen Recorder aktif.")
                }
                lastSplitError = err?.localizedMessage ?: lastSplitError
                remuxed.forEach { runCatching { it.file.delete() } }
            }

            // Tier 2 (Local File): Zero-codec MP3 frame splitter
            if (finalSegments.isEmpty() && ext == "mp3" && totalDurationMillis > chunkDurationMillis) {
                val mp3Attempt = runCatching {
                    splitMp3ByDurationBytes(sourceFile, dir, totalDurationMillis, chunkDurationMillis)
                }
                val mp3Segments = mp3Attempt.getOrDefault(emptyList())
                if (mp3Segments.size >= 2) {
                    finalSegments = mp3Segments
                } else {
                    lastSplitError = mp3Attempt.exceptionOrNull()?.localizedMessage ?: lastSplitError
                    mp3Segments.forEach { runCatching { it.file.delete() } }
                }
            }

            // Tier 3 (Local File): Universal MediaCodec decode -> 16kHz mono WAV chunks
            if (finalSegments.isEmpty()) {
                val wavAttempt = runCatching {
                    splitByDecodingToWav16kMono(
                        configureExtractor = { it.setDataSource(sourceFile.absolutePath) },
                        outputDir = dir,
                        chunkDurationSeconds = chunkDurationSeconds
                    )
                }
                val wavSegments = wavAttempt.getOrDefault(emptyList())
                val wavTotalMs = wavSegments.sumOf { it.durationMillis }
                if (wavSegments.size >= minExpected && isSplitDurationComplete(wavTotalMs, totalDurationMillis)) {
                    finalSegments = wavSegments
                } else if (wavSegments.size >= minExpected && totalDurationMillis <= 0L) {
                    finalSegments = wavSegments
                } else {
                    val err = wavAttempt.exceptionOrNull()
                    if (err is NoAudioTrackException) {
                        runCatching { sourceFile.delete() }
                        error("Video tidak memiliki track audio. Pastikan sumber suara di Screen Recorder aktif.")
                    }
                    lastSplitError = err?.localizedMessage ?: lastSplitError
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
            if (isVideoSource) {
                runCatching { sourceFile.delete() }
                error(
                    "Gagal mengekstrak audio dari rekaman layar" +
                        (lastSplitError?.let { ": $it" } ?: ".")
                )
            }
            require(sourceFile.length() <= MAX_INLINE_AUDIO_BYTES) {
                "Audio terlalu besar (${sourceFile.length() / (1024 * 1024)} MB) dan gagal dipecah" +
                    (lastSplitError?.let { ": $it" } ?: ".")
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
                ),
                fallbackNote = if (needsSplit) lastSplitError else null
            )
        }
    }

    private fun splitAacMp4Lossless(
        configureExtractor: (MediaExtractor) -> Unit,
        outputDir: File,
        chunkDurationMicros: Long,
        allowSingleSegmentForVideo: Boolean
    ): List<ImportedChunkSegment> {
        val extractor = MediaExtractor()
        configureExtractor(extractor)

        val anyAudioTrack = (0 until extractor.trackCount).firstOrNull { index ->
            extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty().startsWith("audio/")
        }
        if (anyAudioTrack == null) {
            extractor.release()
            throw NoAudioTrackException()
        }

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

        return if (allowSingleSegmentForVideo || results.size >= 2) results else results
    }

    private fun splitMp3ByDurationBytes(
        sourceFile: File,
        outputDir: File,
        totalDurationMillis: Long,
        chunkDurationMillis: Long
    ): List<ImportedChunkSegment> {
        val totalBytes = sourceFile.length()
        if (totalBytes <= 4096L || totalDurationMillis <= chunkDurationMillis) return emptyList()

        val chunkCount = ((totalDurationMillis + chunkDurationMillis - 1L) / chunkDurationMillis).toInt().coerceAtLeast(2)
        val bytesPerChunk = (totalBytes / chunkCount).coerceAtLeast(16 * 1024L)
        val allBytes = sourceFile.readBytes()

        var cursor = if (allBytes.size > 10 && allBytes[0] == 'I'.code.toByte() && allBytes[1] == 'D'.code.toByte() && allBytes[2] == '3'.code.toByte()) {
            val tagSize = ((allBytes[6].toInt() and 0x7F) shl 21) or
                ((allBytes[7].toInt() and 0x7F) shl 14) or
                ((allBytes[8].toInt() and 0x7F) shl 7) or
                (allBytes[9].toInt() and 0x7F)
            (10 + tagSize).coerceIn(0, allBytes.size)
        } else {
            0
        }

        fun findNextMp3Sync(fromIndex: Int): Int {
            var i = fromIndex.coerceIn(0, allBytes.size - 2)
            while (i < allBytes.size - 1) {
                val b0 = allBytes[i].toInt() and 0xFF
                val b1 = allBytes[i + 1].toInt() and 0xFF
                if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return i
                i++
            }
            return allBytes.size
        }

        val segments = mutableListOf<ImportedChunkSegment>()
        var seq = 1
        while (cursor < allBytes.size) {
            val rawEnd = (cursor + bytesPerChunk.toInt()).coerceAtMost(allBytes.size)
            val end = if (rawEnd >= allBytes.size - 4096) allBytes.size else findNextMp3Sync(rawEnd)
            val sliceLen = end - cursor
            if (sliceLen > 1024) {
                val outFile = File(outputDir, "chunk_%03d.mp3".format(seq))
                if (outFile.exists()) outFile.delete()
                FileOutputStream(outFile).use { it.write(allBytes, cursor, sliceLen) }
                val startMs = ((seq - 1).toLong() * chunkDurationMillis).coerceAtMost(totalDurationMillis)
                val durMs = (totalDurationMillis - startMs).coerceAtMost(chunkDurationMillis).coerceAtLeast(1000L)
                segments += ImportedChunkSegment(seq, outFile, startMs, durMs)
                seq++
            }
            if (end <= cursor) break
            cursor = end
        }
        return segments
    }

    private fun splitByDecodingToWav16kMono(
        configureExtractor: (MediaExtractor) -> Unit,
        outputDir: File,
        chunkDurationSeconds: Int
    ): List<ImportedChunkSegment> {
        val extractor = MediaExtractor()
        configureExtractor(extractor)
        val audioTrackIndex = (0 until extractor.trackCount).firstOrNull { index ->
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            mime.startsWith("audio/")
        } ?: run {
            extractor.release()
            throw NoAudioTrackException()
        }

        val inputFormat = extractor.getTrackFormat(audioTrackIndex)
        val inputMime = inputFormat.getString(MediaFormat.KEY_MIME) ?: run {
            extractor.release()
            error("Audio track MIME type is missing")
        }
        val existingMax = if (inputFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            inputFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
        } else {
            0
        }
        inputFormat.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, maxOf(existingMax, 256 * 1024))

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
        var isFloatPcm = false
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
        val stagingBuffer = ByteBuffer.allocate(512 * 1024)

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
                                stagingBuffer.clear()
                                val readSize = extractor.readSampleData(stagingBuffer, 0)
                                if (readSize < 0) {
                                    decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    extractorDone = true
                                    decoderEosSent = true
                                } else {
                                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                                    val copyLen = readSize.coerceAtMost(inBuf.capacity())
                                    inBuf.clear()
                                    stagingBuffer.position(0)
                                    stagingBuffer.limit(copyLen)
                                    inBuf.put(stagingBuffer)
                                    decoder.queueInputBuffer(inIdx, 0, copyLen, pts, 0)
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
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            isFloatPcm = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = decoder.getOutputBuffer(outIdx)
                        if (decoderInfo.size > 0 && outBuf != null) {
                            outBuf.position(decoderInfo.offset)
                            outBuf.limit(decoderInfo.offset + decoderInfo.size)
                            val pcmChunk = ByteArray(decoderInfo.size)
                            outBuf.get(pcmChunk)

                            val bytesPerSample = if (isFloatPcm) 4 else 2
                            val frameBytes = bytesPerSample * currentChannels
                            val frameCount = pcmChunk.size / frameBytes
                            val step = currentSampleRate.toDouble() / targetSampleRate.toDouble()
                            val leBuf = ByteBuffer.wrap(pcmChunk).order(ByteOrder.LITTLE_ENDIAN)

                            var idx = resamplePhase
                            while (idx < frameCount) {
                                val frameIndex = idx.toInt()
                                val baseByte = frameIndex * frameBytes
                                val monoSample: Short = if (isFloatPcm) {
                                    var sumF = 0f
                                    for (ch in 0 until currentChannels) {
                                        sumF += leBuf.getFloat(baseByte + ch * 4)
                                    }
                                    ((sumF / currentChannels).coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                                } else {
                                    var sum = 0
                                    for (ch in 0 until currentChannels) {
                                        sum += leBuf.getShort(baseByte + ch * 2).toInt()
                                    }
                                    (sum / currentChannels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                                }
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

    private fun readDurationMillisFromUri(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }.getOrDefault(0L).also {
            runCatching { retriever.release() }
        }
    }

    private fun readDurationMillisFromFile(file: File): Long {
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

    private fun resolveFileSizeBytes(uri: Uri): Long {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !cursor.isNull(idx)) return cursor.getLong(idx)
                }
            }
        return 0L
    }

    private class NoAudioTrackException : IllegalStateException("No audio track found inside media file")

    companion object {
        private const val TARGET_WAV_SAMPLE_RATE = 16_000
        private const val MAX_SINGLE_CHUNK_BYTES = 8L * 1024L * 1024L
        private const val MAX_INLINE_AUDIO_BYTES = 19L * 1024L * 1024L

        internal fun resolveExtension(rawName: String, mime: String): String {
            val fromName = if (rawName.contains('.')) rawName.substringAfterLast('.').lowercase() else ""
            val allowed = setOf(
                "m4a", "mp4", "mp3", "wav", "ogg", "opus", "webm", "flac", "aac", "3gp", "amr",
                "mkv", "mov"
            )
            if (fromName in allowed) return fromName
            return when {
                mime.contains("matroska") -> "mkv"
                mime.contains("quicktime") -> "mov"
                mime.contains("video/mp4") -> "mp4"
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

        internal fun isVideoMimeOrExtension(mime: String, ext: String): Boolean =
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "webm")

        internal fun isSplitDurationComplete(splitTotalMillis: Long, sourceDurationMillis: Long): Boolean {
            if (splitTotalMillis <= 0L) return false
            if (sourceDurationMillis <= 0L) return true
            return splitTotalMillis >= (sourceDurationMillis * 0.80).toLong()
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
                putInt(16)
                putShort(1)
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
