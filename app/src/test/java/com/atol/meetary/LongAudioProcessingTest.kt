package com.atol.meetary

import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.recording.AudioImportChunker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
