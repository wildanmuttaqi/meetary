package com.atol.meetary

import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.SummaryLanguage
import com.atol.meetary.data.remote.GeminiPrompts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiResponseParserTest {

    @Test
    fun parseChunkExtraction_stripsMarkdownFencesAndParsesFields() {
        val raw = """
            ```json
            {
              "transcript": "Kita rilis beta hari Jumat.",
              "summaryNotes": "Tim menyepakati jadwal rilis beta pada hari Jumat.",
              "decisions": ["Rilis beta dijadwalkan hari Jumat"],
              "actionItems": [
                {
                  "description": "Siapkan build release",
                  "owner": "Budi",
                  "dueHint": "Kamis sore"
                }
              ]
            }
            ```
        """.trimIndent()

        val parsed = GeminiPrompts.parseChunkExtraction(raw)

        assertEquals("Kita rilis beta hari Jumat.", parsed.transcript)
        assertEquals(1, parsed.decisions.size)
        assertEquals("Rilis beta dijadwalkan hari Jumat", parsed.decisions.first())
        assertEquals(1, parsed.actionItems.size)
        assertEquals("Budi", parsed.actionItems.first().owner)
        assertEquals("Kamis sore", parsed.actionItems.first().dueHint)
    }

    @Test
    fun parseFinalSummary_fallsBackCleanlyOnPlainText() {
        val raw = "Ringkasan teks biasa tanpa format JSON."
        val parsed = GeminiPrompts.parseFinalSummary(raw)

        assertEquals(raw, parsed.overview)
        assertTrue(parsed.decisions.isEmpty())
        assertTrue(parsed.actionItems.isEmpty())
    }

    @Test
    fun resolveLanguageDirective_respectsFollowUiAndOverrides() {
        val idFollow = GeminiPrompts.resolveLanguageDirective(SummaryLanguage.FOLLOW_UI, AppLanguage.ID)
        val enFollow = GeminiPrompts.resolveLanguageDirective(SummaryLanguage.FOLLOW_UI, AppLanguage.EN)
        val autoMode = GeminiPrompts.resolveLanguageDirective(SummaryLanguage.AUTO, AppLanguage.ID)

        assertTrue(idFollow.contains("Bahasa Indonesia"))
        assertTrue(enFollow.contains("English"))
        assertTrue(autoMode.contains("primary language spoken"))
    }
}
