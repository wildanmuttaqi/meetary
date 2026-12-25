package com.atol.meetary

import com.atol.meetary.data.remote.GeminiPrompts
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.recording.AudioImportChunker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class LongAudioProcessingTest {

    @Test
    fun splitDurationCheck_rejectsTruncated8MinOf23MinAudio() {
        val source23MinMs = 23L * 60_000L
        val truncated8MinMs = 8L * 60_000L
        val full23MinMs = 22L * 60_000L + 55_000L

        assertFalse(AudioImportChunker.isSplitDurationComplete(truncated8MinMs, source23MinMs))
        assertTrue(AudioImportChunker.isSplitDurationComplete(full23MinMs, source23MinMs))
    }

    @Test
    fun wavHeaderBuilder_producesValid16kMonoRiffWaveHeader() {
        val dataBytes = 16_000L * 2L * 120L // 2 minutes of 16kHz mono 16-bit PCM
        val header = AudioImportChunker.buildWavHeaderBytes(dataBytes, sampleRate = 16_000, channels = 1)
        assertEquals(44, header.size)
        assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(header, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(header, 36, 4, Charsets.US_ASCII))
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1.toShort(), bb.getShort(20)) // PCM
        assertEquals(1.toShort(), bb.getShort(22)) // Mono
        assertEquals(16_000, bb.getInt(24)) // Sample rate
        assertEquals(dataBytes.toInt(), bb.getInt(40)) // Data chunk size
    }

    @Test
    fun repetitionLoopSanitizer_collapsesRunawaySyllableLoops() {
        val loopy = "Sehingga memiliki daya dan cukup bertenaga untuk kita " +
            List(120) { "se-" }.joinToString(" ")
        val cleaned = GeminiPrompts.collapseRepetitionLoops(loopy)
        assertEquals("Sehingga memiliki daya dan cukup bertenaga untuk kita se-", cleaned)
    }

    @Test
    fun rpmSpacing_scalesSafelyForFreeTierModels() {
        assertEquals(12_800L, MeetingRepository.computeMinChunkSpacingMillis(5))
        assertEquals(6_800L, MeetingRepository.computeMinChunkSpacingMillis(10))
        assertEquals(4_800L, MeetingRepository.computeMinChunkSpacingMillis(15))
        assertEquals(2_500L, MeetingRepository.computeMinChunkSpacingMillis(null))
    }

    @Test
    fun retryAfterParser_extractsServerDelayAndFallsBackCleanly() {
        assertEquals(
            15_700L,
            MeetingRepository.parseRetryAfterMillis("HTTP 429: Quota exceeded, please retry in 14.2s.", 1)
        )
        assertEquals(
            15_000L,
            MeetingRepository.parseRetryAfterMillis("HTTP 429: Resource exhausted", 1)
        )
        assertEquals(
            30_000L,
            MeetingRepository.parseRetryAfterMillis("HTTP 429: Resource exhausted", 2)
        )
        assertEquals(
            45_000L,
            MeetingRepository.parseRetryAfterMillis("HTTP 429: Resource exhausted", 3)
        )
    }

    @Test
    fun baseSystemPrompt_usesDefaultAndRespectsCustomOverride() {
        val defaultPrompt = GeminiPrompts.resolveBaseSystemPrompt("")
        assertTrue(defaultPrompt.contains("COMPLETENESS OVER BREVITY"))
        assertTrue(defaultPrompt.contains("FULL TIMELINE COVERAGE"))

        val custom = "Selalu rangkum dalam format poin teknis lengkap."
        assertEquals(custom, GeminiPrompts.resolveBaseSystemPrompt("  $custom  "))
    }
}
