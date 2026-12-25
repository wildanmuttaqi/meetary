package com.atol.meetary

import com.atol.meetary.data.backup.EncryptedBackupManager
import com.atol.meetary.data.backup.MeetaryBackupSnapshot
import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.MeetingBookmarkEntity
import com.atol.meetary.data.local.MeetingEntity
import com.atol.meetary.data.local.MeetingStatus
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.local.SummaryLanguage
import com.atol.meetary.data.remote.ChunkExtractionPayload
import com.atol.meetary.data.remote.GeminiModelCatalog
import com.atol.meetary.data.remote.GeminiPrompts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ExtendedFeaturesTest {

    @Test
    fun encryptedBackup_roundTripRestoresExactData() {
        val snapshot = MeetaryBackupSnapshot(
            meetings = listOf(
                MeetingEntity(
                    id = "m-backup-1",
                    title = "Review Arsitektur",
                    createdAtMillis = 1_700_000_000_000L,
                    updatedAtMillis = 1_700_000_500_000L,
                    status = MeetingStatus.COMPLETED,
                    overview = "Menyepakati jadwal migrasi database.",
                    decisions = listOf("Migrasi dilakukan Sabtu malam"),
                    projectTag = "Core API",
                    template = MeetingTemplate.CLIENT
                )
            ),
            actionItems = listOf(
                ActionItemEntity(
                    id = "a-1",
                    meetingId = "m-backup-1",
                    description = "Siapkan skrip rollback",
                    owner = "Dina",
                    dueHint = "Jumat"
                )
            ),
            bookmarks = listOf(
                MeetingBookmarkEntity(
                    id = "b-1",
                    meetingId = "m-backup-1",
                    offsetMillis = 95_000L,
                    note = "Keputusan rollback",
                    createdAtMillis = 1_700_000_095_000L
                )
            )
        )

        val encrypted = EncryptedBackupManager.encryptSnapshot(snapshot, "sandi-aman-123")
        val restored = EncryptedBackupManager.decryptSnapshot(encrypted, "sandi-aman-123")

        assertEquals(1, restored.meetings.size)
        assertEquals("Review Arsitektur", restored.meetings.first().title)
        assertEquals("Core API", restored.meetings.first().projectTag)
        assertEquals(MeetingTemplate.CLIENT, restored.meetings.first().template)
        assertEquals(1, restored.actionItems.size)
        assertEquals(1, restored.bookmarks.size)
    }

    @Test
    fun encryptedBackup_rejectsWrongPassphrase() {
        val snapshot = MeetaryBackupSnapshot()
        val encrypted = EncryptedBackupManager.encryptSnapshot(snapshot, "passphrase-benar")
        try {
            EncryptedBackupManager.decryptSnapshot(encrypted, "passphrase-salah")
            fail("Expected decryption failure for wrong passphrase")
        } catch (_: Exception) {
            // Expected AEADBadTagException
        }
    }

    @Test
    fun finalMergePrompt_includesTemplateGlossaryAndBookmarks() {
        val prompt = GeminiPrompts.buildFinalMergePrompt(
            meetingTitle = "Standup Mobile",
            template = MeetingTemplate.STANDUP,
            chunkExtracts = listOf(1 to ChunkExtractionPayload(summaryNotes = "Progres login selesai.")),
            bookmarks = listOf(
                MeetingBookmarkEntity("bm1", "m1", 125_000L, "Blocker API sandbox", 1000L)
            ),
            summaryLanguage = SummaryLanguage.ID,
            appLanguage = AppLanguage.ID,
            glossaryTerms = "Meetary, ATOL, Wildan"
        )

        assertTrue(prompt.contains("blockers"))
        assertTrue(prompt.contains("Meetary, ATOL, Wildan"))
        assertTrue(prompt.contains("[02:05] Blocker API sandbox"))
    }

    @Test
    fun askMeetingPrompt_includesMeetingContextAndQuestion() {
        val meeting = MeetingEntity(
            id = "m2",
            title = "Rapat Produk",
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
            overview = "Peluncuran fitur impor audio dijadwalkan bulan depan."
        )
        val prompt = GeminiPrompts.buildAskMeetingPrompt(
            details = MeetingWithDetails(meeting, emptyList(), emptyList()),
            question = "Kapan fitur impor audio rilis?",
            summaryLanguage = SummaryLanguage.FOLLOW_UI,
            appLanguage = AppLanguage.ID
        )

        assertTrue(prompt.contains("Peluncuran fitur impor audio"))
        assertTrue(prompt.contains("Kapan fitur impor audio rilis?"))
    }

    @Test
    fun modelCatalog_defaultsToFlashLiteLatestAndMergesLiveModels() {
        assertEquals("gemini-flash-lite-latest", GeminiModelCatalog.DEFAULT_MODEL_ID)
        val live = listOf(
            GeminiModelCatalog.inferMetadata("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", isLiveSynced = true),
            GeminiModelCatalog.inferMetadata("gemini-3.8-flash", "Gemini 3.8 Flash", isLiveSynced = true)
        )
        val merged = GeminiModelCatalog.mergeWithLiveModels(live)
        assertEquals("gemini-flash-lite-latest", merged.first().id)
        assertTrue(merged.any { it.id == "gemini-3.5-flash-lite" && it.rpmLimit == 15 && it.rpdLimit == 500 })
        assertTrue(merged.any { it.id == "gemini-3.8-flash" && it.rpmLimit == 5 && it.rpdLimit == 20 })
    }
}
