package com.atol.meetary

import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.MeetingEntity
import com.atol.meetary.data.local.MeetingStatus
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.data.repository.SummaryMarkdownFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryFormatterTest {

    @Test
    fun formatTimestamp_rendersMinutesAndHoursCorrectly() {
        assertEquals("00:00", MeetingRepository.formatTimestamp(0L))
        assertEquals("02:05", MeetingRepository.formatTimestamp(125_000L))
        assertEquals("01:02:05", MeetingRepository.formatTimestamp(3_725_000L))
    }

    @Test
    fun isGenericMeetingTitle_detectsDefaultTitles() {
        assertTrue(MeetingRepository.isGenericMeetingTitle("Rapat"))
        assertTrue(MeetingRepository.isGenericMeetingTitle("Meeting 25 Dec"))
        assertFalse(MeetingRepository.isGenericMeetingTitle("Review Anggaran Q4"))
    }

    @Test
    fun markdownFormatter_includesOverviewDecisionsAndChecklist() {
        val meeting = MeetingEntity(
            id = "m1",
            title = "Sinkronisasi Mobile",
            createdAtMillis = 1_700_000_000_000L,
            updatedAtMillis = 1_700_000_100_000L,
            durationMillis = 600_000L,
            status = MeetingStatus.COMPLETED,
            overview = "Membahas migrasi API pembayaran.",
            decisions = listOf("Gunakan endpoint v2 mulai Senin")
        )
        val items = listOf(
            ActionItemEntity(
                id = "a1",
                meetingId = "m1",
                description = "Uji webhook staging",
                owner = "Rina",
                dueHint = "Rabu",
                isCompleted = true,
                sortOrder = 0
            ),
            ActionItemEntity(
                id = "a2",
                meetingId = "m1",
                description = "Perbarui dokumen SDK",
                isCompleted = false,
                sortOrder = 1
            )
        )

        val md = SummaryMarkdownFormatter.format(MeetingWithDetails(meeting, emptyList(), items))

        assertTrue(md.contains("# Sinkronisasi Mobile"))
        assertTrue(md.contains("1. Gunakan endpoint v2 mulai Senin"))
        assertTrue(md.contains("- [x] Uji webhook staging (Rina, Rabu)"))
        assertTrue(md.contains("- [ ] Perbarui dokumen SDK"))
    }
}
