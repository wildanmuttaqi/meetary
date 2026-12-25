package com.atol.meetary.data.remote

import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.DiscussionTopic
import com.atol.meetary.data.local.MeetingBookmarkEntity
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.data.local.SummaryLanguage
import com.atol.meetary.data.repository.MeetingRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ChunkExtractionPayload(
    val transcript: String = "",
    val summaryNotes: String = "",
    val participants: List<String> = emptyList(),
    val decisions: List<String> = emptyList(),
    val actionItems: List<ExtractedActionItem> = emptyList(),
    val openIssues: List<String> = emptyList()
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
    val participants: List<String> = emptyList(),
    val agenda: List<String> = emptyList(),
    val overview: String = "",
    val discussionTopics: List<DiscussionTopic> = emptyList(),
    val decisions: List<String> = emptyList(),
    val actionItems: List<ExtractedActionItem> = emptyList(),
    val openIssues: List<String> = emptyList()
)

@Serializable
data class DocumentBreakdownPayload(
    val suggestedTitle: String = "",
    val documentSummary: String = "",
    val processSteps: List<String> = emptyList(),
    val brainstormPrompts: List<String> = emptyList(),
    val mindMapRoot: MindMapNode = MindMapNode(id = "root", label = "")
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
            "Organize the Minutes of Meeting (MoM) cleanly around agenda items, discussion topics, concrete decisions, action items, and unresolved open issues."
        MeetingTemplate.STANDUP ->
            "Organize the MoM discussion topics around completed updates, work in progress, and blockers raised by participants."
        MeetingTemplate.INTERVIEW ->
            "Organize the MoM discussion topics around candidate background, strengths, concerns, and hiring next steps. Record consensus under decisions and unanswered checks under openIssues."
        MeetingTemplate.CLIENT ->
            "Organize the MoM around client requirements, scope or commercial agreements, deliverables with owners, and risks or pending confirmations under openIssues."
        MeetingTemplate.LECTURE ->
            "Organize the MoM around main thesis, core concepts per topic, key conclusions under decisions, and follow-up questions under openIssues."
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
              "transcript": "Concise, accurate verbatim or near-verbatim transcript of spoken content in this segment. Leave empty string if silent or unintelligible.",
              "summaryNotes": "2 to 4 concise factual sentences summarizing what was discussed in this segment.",
              "participants": ["Names or roles of speakers or attendees explicitly mentioned in this segment. Empty array if none."],
              "decisions": ["Explicit decisions agreed upon in this segment. Empty array if none."],
              "actionItems": [
                {
                  "description": "Concrete follow-up task mentioned in this segment",
                  "owner": "Person or team name if explicitly mentioned, otherwise empty string",
                  "dueHint": "Deadline or timeframe if explicitly mentioned, otherwise empty string"
                }
              ],
              "openIssues": ["Unresolved questions, blockers, or deferred items mentioned in this segment. Empty array if none."]
            }
            $glossaryBlock
            Rules:
            - $langInstruction
            - Do not invent facts, names, dates, or decisions that were not spoken.
            - Never repeat syllables, hyphenated fragments, or words in a loop; if speech becomes unclear or silent, end that sentence cleanly.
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
                if (chunk.participants.isNotEmpty()) {
                    appendLine("Participants mentioned: ${chunk.participants.joinToString(", ")}")
                }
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
                if (chunk.openIssues.isNotEmpty()) {
                    appendLine("Open Issues: ${chunk.openIssues.joinToString("; ")}")
                }
                appendLine()
            }
        }

        return """
            Combine the ordered meeting segments below into a structured Minutes of Meeting (MoM) for "$meetingTitle".
            Template guidance: $templateGuidance
            Return ONLY valid JSON matching this exact structure:
            {
              "suggestedTitle": "Short, specific meeting title (3 to 7 words) reflecting the actual topic discussed.",
              "participants": ["Deduplicated names or roles of participants explicitly mentioned. Empty array if none."],
              "agenda": ["Short ordered list of main agenda topics covered in the meeting."],
              "overview": "A concise executive summary (1 to 2 paragraphs) stating the meeting purpose and overall outcome.",
              "discussionTopics": [
                {
                  "topic": "Short topic heading",
                  "summary": "Key points, context, and perspectives discussed on this topic.",
                  "outcome": "Conclusion or agreed direction for this topic (empty string if purely informational)."
                }
              ],
              "decisions": ["Deduplicated list of concrete decisions finalized in the meeting."],
              "actionItems": [
                {
                  "description": "Clear, actionable task",
                  "owner": "Responsible person/team if mentioned, otherwise empty string",
                  "dueHint": "Deadline if mentioned, otherwise empty string"
                }
              ],
              "openIssues": ["Unresolved questions, risks, or parking lot topics deferred to a future follow-up. Empty array if none."]
            }
            $glossaryBlock$bookmarksBlock
            Rules:
            - $langInstruction
            - Deduplicate repeated points across consecutive segments.
            - Keep short meetings concise; only include discussionTopics or openIssues supported by the audio.
            - Never invent participants, owners, deadlines, or facts not supported by the segments.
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
            if (details.meeting.participants.isNotEmpty()) {
                appendLine("Participants: ${details.meeting.participants.joinToString(", ")}")
            }
            if (details.meeting.agenda.isNotEmpty()) {
                appendLine("Agenda: ${details.meeting.agenda.joinToString("; ")}")
            }
            if (details.meeting.overview.isNotBlank()) {
                appendLine("Overview: ${details.meeting.overview}")
            }
            if (details.meeting.discussionTopics.isNotEmpty()) {
                appendLine("Discussion Topics:")
                details.meeting.discussionTopics.forEach { t ->
                    appendLine("- ${t.topic}: ${t.summary} ${if (t.outcome.isNotBlank()) "(Outcome: ${t.outcome})" else ""}")
                }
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
            if (details.meeting.openIssues.isNotEmpty()) {
                appendLine("Open Issues:")
                details.meeting.openIssues.forEach { issue -> appendLine("- $issue") }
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
        val parsed = runCatching {
            lenientJson.decodeFromString<ChunkExtractionPayload>(cleaned)
        }.getOrElse {
            ChunkExtractionPayload(
                transcript = "",
                summaryNotes = rawText.trim().take(1200)
            )
        }
        return parsed.copy(
            transcript = collapseRepetitionLoops(parsed.transcript),
            summaryNotes = collapseRepetitionLoops(parsed.summaryNotes)
        )
    }

    // Detects and collapses pathological LLM token loops (e.g. "se- se- se- se- se-...").
    internal fun collapseRepetitionLoops(raw: String): String {
        val text = raw.trim()
        if (text.length < 24) return text
        // Collapse any 1 to 24 char token/phrase repeated 5+ consecutive times (with optional spaces).
        val repeatedUnit = Regex("""(\S(?:\s?\S){0,22}?)(?:\s+\1){4,}""", RegexOption.IGNORE_CASE)
        val collapsed = repeatedUnit.replace(text) { match -> match.groupValues[1] }
        return collapsed.replace(Regex("""\s{2,}"""), " ").trim()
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

    fun buildDocumentBreakdownPrompt(
        titleHint: String,
        documentText: String,
        summaryLanguage: SummaryLanguage,
        appLanguage: AppLanguage,
        glossaryTerms: String = ""
    ): String {
        val langInstruction = resolveLanguageDirective(summaryLanguage, appLanguage)
        val glossaryBlock = if (glossaryTerms.isNotBlank()) {
            "\nKnown organization terms and roles:\n$glossaryTerms\n"
        } else {
            ""
        }
        val bodyBlock = if (documentText.isNotBlank()) {
            "\nDocument text:\n$documentText\n"
        } else {
            "\nAnalyze the attached PDF document completely.\n"
        }

        return """
            Analyze this SOP, business workflow, or project document (hint title: "$titleHint") and break it down into a structured brainstorming Mind Map.
            Return ONLY valid JSON matching this exact structure:
            {
              "suggestedTitle": "Clear document title (3 to 8 words)",
              "documentSummary": "Concise 1 to 2 paragraph explanation of the document's goal, scope, and main actors.",
              "processSteps": ["Ordered end-to-end steps of the SOP or business flow (concise, concrete)."],
              "brainstormPrompts": ["5 to 8 sharp brainstorming questions, edge cases, bottleneck checks, or improvement ideas grounded in this document."],
              "mindMapRoot": {
                "id": "root",
                "label": "Central topic of the document (short)",
                "note": "One-sentence core purpose",
                "category": "root",
                "children": [
                  {
                    "id": "b1",
                    "label": "Main branch (e.g. Aktor & Peran, Alur Proses, Risiko & Kontrol, Ide Pengembangan)",
                    "note": "Short explanation of this branch",
                    "category": "process | role | risk | idea | question",
                    "children": [
                      {
                        "id": "b1_1",
                        "label": "Concise sub-node label (3 to 8 words)",
                        "note": "Specific detail or brainstorming angle from the document",
                        "category": "process | role | risk | idea | question",
                        "children": []
                      }
                    ]
                  }
                ]
              }
            }
            $glossaryBlock
            Rules:
            - $langInstruction
            - Build 4 to 6 meaningful top-level mind map branches, each with 2 to 5 concrete sub-nodes (and optional 3rd-level children where helpful).
            - Keep node labels short and scannable so they read cleanly on a mobile mind map canvas.
            - Ground every step, role, and branch in the actual document; mark brainstorming ideas clearly as ideas/questions.
            - Do not use em dashes in your writing.
            - Return raw JSON only without markdown fences.
            $bodyBlock
        """.trimIndent()
    }

    fun parseDocumentBreakdown(rawText: String, fallbackTitle: String): DocumentBreakdownPayload {
        val cleaned = extractJsonObject(rawText)
        val parsed = runCatching {
            lenientJson.decodeFromString<DocumentBreakdownPayload>(cleaned)
        }.getOrElse {
            DocumentBreakdownPayload(
                suggestedTitle = fallbackTitle,
                documentSummary = rawText.trim().take(2000),
                mindMapRoot = MindMapNode(id = "root", label = fallbackTitle)
            )
        }
        val normalizedRoot = assignUniqueNodeIds(
            node = if (parsed.mindMapRoot.label.isBlank()) {
                parsed.mindMapRoot.copy(label = parsed.suggestedTitle.ifBlank { fallbackTitle })
            } else {
                parsed.mindMapRoot
            },
            prefix = "n"
        )
        return parsed.copy(
            suggestedTitle = parsed.suggestedTitle.ifBlank { fallbackTitle },
            mindMapRoot = normalizedRoot
        )
    }

    private fun assignUniqueNodeIds(node: MindMapNode, prefix: String): MindMapNode {
        val fixedChildren = node.children.mapIndexed { idx, child ->
            assignUniqueNodeIds(child, "${prefix}_$idx")
        }
        return node.copy(
            id = prefix,
            label = node.label.trim(),
            note = node.note.trim(),
            children = fixedChildren
        )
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
