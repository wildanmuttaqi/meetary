package com.atol.meetary

import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.DiscussionTopic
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
    fun markdownFormatter_includesFullMomStructureAndActionTable() {
        val meeting = MeetingEntity(
            id = "m1",
            title = "Sinkronisasi Mobile",
            createdAtMillis = 1_700_000_000_000L,
            updatedAtMillis = 1_700_000_100_000L,
            durationMillis = 600_000L,
            status = MeetingStatus.COMPLETED,
            participants = listOf("Rina", "Budi"),
            agenda = listOf("Migrasi API Pembayaran", "Jadwal Rilis"),
            overview = "Membahas migrasi API pembayaran.",
            discussionTopics = listOf(
                DiscussionTopic(
                    topic = "Webhook Staging",
                    summary = "Pengujian webhook staging berjalan lancar.",
                    outcome = "Siap naik ke produksi Senin."
                )
            ),
            decisions = listOf("Gunakan endpoint v2 mulai Senin"),
            openIssues = listOf("Menunggu konfirmasi batas rate limit mitra")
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

        assertTrue(md.contains("# MoM: Sinkronisasi Mobile"))
        assertTrue(md.contains("Rina, Budi"))
        assertTrue(md.contains("## Agenda"))
        assertTrue(md.contains("### 1. Webhook Staging"))
        assertTrue(md.contains("1. Gunakan endpoint v2 mulai Senin"))
        assertTrue(md.contains("| Selesai | Uji webhook staging | Rina | Rabu |"))
        assertTrue(md.contains("| Terbuka | Perbarui dokumen SDK | - | - |"))
        assertTrue(md.contains("## Isu Terbuka / Parking Lot"))
    }
}
