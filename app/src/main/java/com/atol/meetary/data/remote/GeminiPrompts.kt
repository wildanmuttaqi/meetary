package com.atol.meetary.data.remote

import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.MeetingBookmarkEntity
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.local.SummaryLanguage
import com.atol.meetary.data.repository.MeetingRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ChunkExtractionPayload(
    val transcript: String = "",
    val summaryNotes: String = "",
    val decisions: List<String> = emptyList(),
    val actionItems: List<ExtractedActionItem> = emptyList()
)

@Serializable
data class ExtractedActionItem(
    val description: String = "",
    val owner: String = "",
    val dueHint: String = ""
)

@Serializable
data class FinalSummaryPayload(
    val suggestedTitle: String = "",
    val overview: String = "",
    val decisions: List<String> = emptyList(),
    val actionItems: List<ExtractedActionItem> = emptyList()
)

object GeminiPrompts {

    private val lenientJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun resolveLanguageDirective(summaryLanguage: SummaryLanguage, appLanguage: AppLanguage): String {
        val effective = when (summaryLanguage) {
            SummaryLanguage.FOLLOW_UI -> if (appLanguage == AppLanguage.EN) SummaryLanguage.EN else SummaryLanguage.ID
            else -> summaryLanguage
        }
        return when (effective) {
            SummaryLanguage.ID -> "Write all output fields in clear, natural Bahasa Indonesia."
            SummaryLanguage.EN -> "Write all output fields in clear, natural English."
            SummaryLanguage.AUTO, SummaryLanguage.FOLLOW_UI -> "Write output in the primary language spoken in the meeting."
        }
    }

    fun templateDirective(template: MeetingTemplate): String = when (template) {
        MeetingTemplate.GENERAL ->
            "Focus on meeting purpose, core discussion points, clear decisions, and concrete follow-up tasks."
        MeetingTemplate.STANDUP ->
            "Structure the overview around what was completed, current work in progress, and blockers raised by team members."
        MeetingTemplate.INTERVIEW ->
            "Structure the overview around candidate background, key strengths, potential concerns, and hiring next steps. Use decisions for evaluation consensus."
        MeetingTemplate.CLIENT ->
            "Structure the overview around client requirements, commercial or timeline agreements, open risks, and deliverables with owners."
        MeetingTemplate.LECTURE ->
            "Structure the overview around the main thesis, core concepts explained, and key references. Use decisions for core conclusions and action items for study or follow-up exercises."
    }

    fun buildChunkExtractionPrompt(
        meetingTitle: String,
        chunkIndex: Int,
        startOffsetFormatted: String,
        summaryLanguage: SummaryLanguage,
        appLanguage: AppLanguage,
        glossaryTerms: String = ""
    ): String {
        val langInstruction = resolveLanguageDirective(summaryLanguage, appLanguage)
        val glossaryBlock = if (glossaryTerms.isNotBlank()) {
            "\nKnown names, teams, and domain terms (prefer exact spelling when heard):\n$glossaryTerms\n"
        } else {
            ""
        }

        return """
            You are processing audio segment #$chunkIndex (starting at $startOffsetFormatted) of a meeting titled "$meetingTitle".
            Listen carefully to the audio segment and return ONLY valid JSON matching this exact structure:
            {
              "transcript": "Concise, accurate verbatim or near-verbatim transcript of spoken content in this segment. Leave empty string if the audio is silent or unintelligible.",
              "summaryNotes": "2 to 4 concise factual sentences summarizing what was discussed in this segment.",
              "decisions": ["Explicit decisions agreed upon in this segment. Empty array if none."],
              "actionItems": [
                {
                  "description": "Concrete follow-up task mentioned in this segment",
                  "owner": "Person or team name if explicitly mentioned, otherwise empty string",
                  "dueHint": "Deadline or timeframe if explicitly mentioned, otherwise empty string"
                }
              ]
            }
            $glossaryBlock
            Rules:
            - $langInstruction
            - Do not invent facts, names, dates, or decisions that were not spoken.
            - Do not use em dashes in your writing.
            - Return raw JSON only without markdown fences.
        """.trimIndent()
    }

    fun buildFinalMergePrompt(
        meetingTitle: String,
        template: MeetingTemplate,
        chunkExtracts: List<Pair<Int, ChunkExtractionPayload>>,
        bookmarks: List<MeetingBookmarkEntity>,
        summaryLanguage: SummaryLanguage,
        appLanguage: AppLanguage,
        glossaryTerms: String = ""
    ): String {
        val langInstruction = resolveLanguageDirective(summaryLanguage, appLanguage)
        val templateGuidance = templateDirective(template)
        val glossaryBlock = if (glossaryTerms.isNotBlank()) {
            "\nDomain glossary and participant names:\n$glossaryTerms\n"
        } else {
            ""
        }
        val bookmarksBlock = if (bookmarks.isNotEmpty()) {
            buildString {
                appendLine("\nUser-marked moments during the meeting (give priority to these timestamps):")
                bookmarks.sortedBy { it.offsetMillis }.forEach { bm ->
                    val ts = MeetingRepository.formatTimestamp(bm.offsetMillis)
                    val note = bm.note.ifBlank { "Marked important moment" }
                    appendLine("- [$ts] $note")
                }
            }
        } else {
            ""
        }

        val segmentsText = buildString {
            for ((index, chunk) in chunkExtracts) {
                appendLine("--- Segment #$index ---")
                if (chunk.summaryNotes.isNotBlank()) {
                    appendLine("Notes: ${chunk.summaryNotes}")
                }
                if (chunk.transcript.isNotBlank()) {
                    appendLine("Transcript: ${chunk.transcript}")
                }
                if (chunk.decisions.isNotEmpty()) {
                    appendLine("Decisions: ${chunk.decisions.joinToString("; ")}")
                }
                if (chunk.actionItems.isNotEmpty()) {
                    val items = chunk.actionItems.joinToString("; ") { item ->
                        listOf(item.description, item.owner, item.dueHint)
                            .filter { it.isNotBlank() }
                            .joinToString(" | ")
                    }
                    appendLine("Action Items: $items")
                }
                appendLine()
            }
        }

        return """
            Combine the ordered meeting segments below into a single cohesive meeting summary for "$meetingTitle".
            Template guidance: $templateGuidance
            Return ONLY valid JSON matching this exact structure:
            {
              "suggestedTitle": "Short, specific meeting title (3 to 7 words) reflecting the actual topic discussed.",
              "overview": "A clear, well-structured executive overview (1 to 3 concise paragraphs) following the template guidance.",
              "decisions": ["Deduplicated list of concrete decisions finalized in the meeting."],
              "actionItems": [
                {
                  "description": "Clear, actionable task",
                  "owner": "Responsible person/team if mentioned, otherwise empty string",
                  "dueHint": "Deadline if mentioned, otherwise empty string"
                }
              ]
            }
            $glossaryBlock$bookmarksBlock
            Rules:
            - $langInstruction
            - Deduplicate repeated points across consecutive segments.
            - Never invent owners, deadlines, or facts not supported by the segments.
            - Do not use em dashes in your writing.
            - Return raw JSON only without markdown fences.

            Meeting segments:
            $segmentsText
        """.trimIndent()
    }

    fun buildAskMeetingPrompt(
        details: MeetingWithDetails,
        question: String,
        summaryLanguage: SummaryLanguage,
        appLanguage: AppLanguage
    ): String {
        val langInstruction = resolveLanguageDirective(summaryLanguage, appLanguage)
        val contextBlock = buildString {
            appendLine("Meeting title: ${details.meeting.title}")
            if (details.meeting.overview.isNotBlank()) {
                appendLine("Overview: ${details.meeting.overview}")
            }
            if (details.meeting.decisions.isNotEmpty()) {
                appendLine("Decisions:")
                details.meeting.decisions.forEachIndexed { idx, d ->
                    appendLine("${idx + 1}. $d")
                }
            }
            if (details.actionItems.isNotEmpty()) {
                appendLine("Action Items:")
                details.actionItems.sortedBy { it.sortOrder }.forEach { a ->
                    val status = if (a.isCompleted) "done" else "open"
                    appendLine("- [$status] ${a.description} (${a.owner} ${a.dueHint})")
                }
            }
            if (details.bookmarks.isNotEmpty()) {
                appendLine("Bookmarks:")
                details.bookmarks.sortedBy { it.offsetMillis }.forEach { bm ->
                    appendLine("- [${MeetingRepository.formatTimestamp(bm.offsetMillis)}] ${bm.note}")
                }
            }
            appendLine("Segment transcripts and notes:")
            details.chunks.sortedBy { it.sequenceIndex }.forEach { chunk ->
                val payload = parseChunkExtractionOrNull(chunk.extractedJson)
                if (payload != null) {
                    val ts = MeetingRepository.formatTimestamp(chunk.startOffsetMillis)
                    appendLine("[Segment #${chunk.sequenceIndex} at $ts]")
                    if (payload.transcript.isNotBlank()) appendLine("Transcript: ${payload.transcript}")
                    if (payload.summaryNotes.isNotBlank()) appendLine("Notes: ${payload.summaryNotes}")
                }
            }
        }

        return """
            Answer the user's question strictly using the meeting record below.
            If the answer is not in the meeting record, state plainly that it was not mentioned in this meeting.
            Rules:
            - $langInstruction
            - Keep the answer direct, factual, and concise (2 to 6 sentences or short bullet list if listing items).
            - Do not use em dashes.

            Meeting record:
            $contextBlock

            User question:
            $question
        """.trimIndent()
    }

    fun parseChunkExtraction(rawText: String): ChunkExtractionPayload {
        val cleaned = extractJsonObject(rawText)
        return runCatching {
            lenientJson.decodeFromString<ChunkExtractionPayload>(cleaned)
        }.getOrElse {
            ChunkExtractionPayload(
                transcript = "",
                summaryNotes = rawText.trim().take(1200)
            )
        }
    }

    fun parseChunkExtractionOrNull(rawJson: String?): ChunkExtractionPayload? {
        if (rawJson.isNullOrBlank()) return null
        return runCatching { lenientJson.decodeFromString<ChunkExtractionPayload>(rawJson) }.getOrNull()
    }

    fun parseFinalSummary(rawText: String): FinalSummaryPayload {
        val cleaned = extractJsonObject(rawText)
        return runCatching {
            lenientJson.decodeFromString<FinalSummaryPayload>(cleaned)
        }.getOrElse {
            FinalSummaryPayload(
                overview = rawText.trim()
            )
        }
    }

    internal fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val firstBrace = trimmed.indexOf('{')
        val lastBrace = trimmed.lastIndexOf('}')
        return if (firstBrace >= 0 && lastBrace > firstBrace) {
            trimmed.substring(firstBrace, lastBrace + 1)
        } else {
            trimmed
        }
    }
}
