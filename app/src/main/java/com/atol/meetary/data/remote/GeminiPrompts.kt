package com.atol.meetary.data.remote

import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.BrainstormItem
import com.atol.meetary.data.local.DiscussionTopic
import com.atol.meetary.data.local.DocumentBreakdownEntity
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
    val hasSpeech: Boolean = true,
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
data class AiMomEditPayload(
    val changeSummary: String = "",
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
    val workflowMermaid: String = "",
    val brainstormPrompts: List<String> = emptyList(),
    val brainstormItems: List<BrainstormItem> = emptyList(),
    val mindMapRoot: MindMapNode = MindMapNode(id = "root", label = "")
)

@Serializable
data class AiBrainstormEditPayload(
    val changeSummary: String = "",
    val brainstormItems: List<BrainstormItem> = emptyList()
)

object GeminiPrompts {

    // Model-agnostic Base Prompt sent via Gemini system_instruction so Flash-Lite, Flash, and Pro deliver consistent, thorough MoMs.
    val DEFAULT_BASE_SYSTEM_PROMPT: String = """
        You are Meetary, a high-precision executive meeting secretary and analyst.
        Your commitment across all AI models:
        1. COMPLETENESS OVER BREVITY: Never compress a rich discussion into vague 1-line summaries like "discussed marketing strategy" or "talked about product specs". Always preserve the actual substance: exact numbers, budgets, prices, percentages, specifications, product/feature names, target dates, options compared, pros/cons, and reasoning ("why").
        2. FULL TIMELINE COVERAGE: Cover every meaningful subject from the beginning, middle, and end of the meeting. Never drop topics from later segments.
        3. TOPIC FIDELITY: Group discussion points strictly according to what was actually discussed in the meeting, giving each major subject its own structured topic with concrete bullet-worthy facts and a clear outcome.
        4. GROUNDED ACCURACY & ZERO HALLUCINATION: Never invent names, products, numbers, dates, decisions, or tasks that were not spoken in the audio/transcript. If the audio is silent, noise-only, too short, or contains no intelligible human speech, NEVER fabricate a fictional meeting or example summary; explicitly report no speech and leave content fields empty. If a spoken detail is ambiguous, note it under openIssues rather than guessing.
        5. CLEAN OUTPUT: Follow the requested JSON schema strictly, avoid repeating words or syllables in loops, and do not use em dashes.
    """.trimIndent()

    fun resolveBaseSystemPrompt(customBasePrompt: String): String =
        customBasePrompt.trim().ifEmpty { DEFAULT_BASE_SYSTEM_PROMPT }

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
            Listen carefully to EVERY spoken detail in this audio segment and return ONLY valid JSON matching this exact structure:
            {
              "hasSpeech": true,
              "transcript": "Accurate, complete near-verbatim transcript of all spoken content in this segment. Preserve exact numbers, prices, specs, product names, and speaker viewpoints. Leave empty string if silent or unintelligible.",
              "summaryNotes": "Detailed factual synthesis of EVERYTHING discussed in this segment (all key topics, concrete numbers/budgets/specs/targets, comparisons, arguments, objections, and conclusions). Leave empty string if hasSpeech is false.",
              "participants": ["Names or roles of speakers or attendees explicitly mentioned in this segment. Empty array if none."],
              "decisions": ["All explicit decisions or agreements made in this segment, including exact figures or criteria if stated. Empty array if none."],
              "actionItems": [
                {
                  "description": "Concrete follow-up task with specific deliverable mentioned in this segment",
                  "owner": "Person or team name if explicitly mentioned, otherwise empty string",
                  "dueHint": "Deadline or timeframe if explicitly mentioned, otherwise empty string"
                }
              ],
              "openIssues": ["Unresolved questions, risks, blockers, or deferred items mentioned in this segment. Empty array if none."]
            }
            $glossaryBlock
            CRITICAL ANTI-HALLUCINATION RULES:
            - First verify whether the audio actually contains intelligible human speech.
            - If the audio is silent, background noise only, tapping/mic clicks only, music only, cut off too short, or contains no intelligible human speech: you MUST set "hasSpeech": false, set "transcript": "", set "summaryNotes": "", and return empty arrays [] for participants, decisions, actionItems, and openIssues.
            - NEVER invent, imagine, or fabricate a sample/placeholder meeting, product name, date, participant, decision, or task when no real speech is heard.
            - $langInstruction
            - Preserve concrete details when speech IS present: numbers, budgets, prices, technical specs, metrics, names, and reasons behind proposals.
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

        val segmentCount = chunkExtracts.size
        return """
            Combine ALL $segmentCount ordered meeting segments below into a thorough, high-fidelity Minutes of Meeting (MoM) for "$meetingTitle".
            Template guidance: $templateGuidance
            Return ONLY valid JSON matching this exact structure:
            {
              "suggestedTitle": "Specific meeting title (3 to 8 words) reflecting the actual core subject discussed.",
              "participants": ["Deduplicated names or roles of participants explicitly mentioned. Empty array if none."],
              "agenda": ["Complete ordered list of every distinct agenda topic actually covered across all $segmentCount segments."],
              "overview": "Comprehensive executive summary (2 to 3 structured paragraphs) covering: (1) meeting objective and context, (2) main substance, concrete specs/figures/proposals discussed, and (3) overall agreements and next direction.",
              "discussionTopics": [
                {
                  "topic": "Specific topic heading matching an actual section of the meeting",
                  "summary": "Thorough, concrete synthesis of all points raised on this topic: include exact numbers, specs, prices, budgets, target metrics, options compared, rationale, and speaker perspectives. Avoid generic one-sentence filler.",
                  "outcome": "Concrete conclusion, consensus, or agreed direction for this topic (empty string only if purely informational)."
                }
              ],
              "decisions": ["Complete, deduplicated list of concrete decisions finalized in the meeting, retaining exact figures, scopes, or conditions."],
              "actionItems": [
                {
                  "description": "Specific, actionable follow-up task with clear deliverable",
                  "owner": "Responsible person/team if mentioned, otherwise empty string",
                  "dueHint": "Deadline or timeframe if mentioned, otherwise empty string"
                }
              ],
              "openIssues": ["All unresolved questions, risks, bottlenecks, or parking lot topics deferred to a future follow-up. Empty array if none."]
            }
            $glossaryBlock$bookmarksBlock
            Strict Quality Rules:
            - $langInstruction
            - DO NOT DROP DETAILS: You must synthesize ALL $segmentCount segments from start to finish. Create one dedicated entry in discussionTopics for EACH distinct subject discussed (for a multi-topic meeting, include 4 to 10+ focused topics rather than lumping everything into 2 generic items).
            - BE CONCRETE, NOT VAGUE: Never write "membahas spesifikasi dan anggaran" without listing the actual specs, numbers, and budget figures spoken in the segments.
            - Deduplicate repeated points across adjacent segments while keeping every unique fact, figure, and argument.
            - Never invent participants, owners, deadlines, products, dates, or facts not supported by the segments. If the segments contain no meaningful spoken content, do NOT fabricate a meeting; keep suggestedTitle empty, state clearly in overview that no audible meeting speech was detected, and leave all lists empty.
            - Do NOT include leading numbers (like "1. ", "01. ") or bullet symbols (like "- ") inside the string items of agenda, decisions, discussionTopics.topic, actionItems.description, or openIssues; the UI numbers them automatically.
            - Do not use em dashes in your writing.
            - Return raw JSON only without markdown fences.

            Meeting segments ($segmentCount total):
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
        val transcriptBlock = buildString {
            details.chunks.sortedBy { it.sequenceIndex }.forEach { chunk ->
                val payload = parseChunkExtractionOrNull(chunk.extractedJson)
                val ts = MeetingRepository.formatTimestamp(chunk.startOffsetMillis)
                if (payload != null) {
                    val verbatim = payload.transcript.trim()
                    val notes = payload.summaryNotes.trim()
                    if (verbatim.isNotBlank() || notes.isNotBlank()) {
                        appendLine("[Segment #${chunk.sequenceIndex} | $ts]")
                        if (verbatim.isNotBlank()) {
                            appendLine(verbatim)
                        } else {
                            appendLine(notes)
                        }
                        if (notes.isNotBlank() && verbatim.isNotBlank()) {
                            appendLine("Segment notes: $notes")
                        }
                        appendLine()
                    }
                } else if (chunk.transcriptPreview.isNotBlank()) {
                    appendLine("[Segment #${chunk.sequenceIndex} | $ts]")
                    appendLine(chunk.transcriptPreview.trim())
                    appendLine()
                }
            }
        }

        val supportingBlock = buildString {
            if (details.meeting.participants.isNotEmpty()) {
                appendLine("Participants: ${details.meeting.participants.joinToString(", ")}")
            }
            if (details.bookmarks.isNotEmpty()) {
                appendLine("Marked moments:")
                details.bookmarks.sortedBy { it.offsetMillis }.forEach { bm ->
                    appendLine("- [${MeetingRepository.formatTimestamp(bm.offsetMillis)}] ${bm.note}")
                }
            }
            if (details.meeting.decisions.isNotEmpty()) {
                appendLine("Recorded decisions:")
                details.meeting.decisions.forEachIndexed { idx, d ->
                    appendLine("${idx + 1}. $d")
                }
            }
            if (details.actionItems.isNotEmpty()) {
                appendLine("Recorded action items:")
                details.actionItems.sortedBy { it.sortOrder }.forEach { a ->
                    val status = if (a.isCompleted) "done" else "open"
                    appendLine("- [$status] ${a.description} (${a.owner} ${a.dueHint})")
                }
            }
        }

        return """
            Answer the user's question about the meeting "${details.meeting.title}" by searching PRIMARILY inside the FULL VERBATIM TRANSCRIPTS below.
            Do NOT rely only on a high-level summary; look directly through every segment transcript to find exact figures, specs, names, quotes, reasoning, and details.
            Only state that a detail was not mentioned if it truly does not appear anywhere in the transcripts or supporting records below.

            Rules:
            - $langInstruction
            - Cite exact numbers, product/feature specs, quotes, and segment timestamps (e.g. [04:00]) from the transcripts whenever relevant.
            - Give a complete, direct, factual answer (use concise bullet points when multiple details or figures answer the question).
            - Never invent information not present in the transcripts.
            - Do not use em dashes.

            === PRIMARY SOURCE: FULL VERBATIM SEGMENT TRANSCRIPTS ===
            ${transcriptBlock.ifBlank { details.meeting.overview.ifBlank { "(No verbatim transcript segments available yet.)" } }}
            ${if (supportingBlock.isNotBlank()) "=== SUPPORTING METADATA (SECONDARY REFERENCE ONLY) ===\n$supportingBlock" else ""}
            User question:
            $question
        """.trimIndent()
    }

    fun buildAiEditMeetingPrompt(
        details: MeetingWithDetails,
        userInstruction: String,
        summaryLanguage: SummaryLanguage,
        appLanguage: AppLanguage,
        glossaryTerms: String = ""
    ): String {
        val langInstruction = resolveLanguageDirective(summaryLanguage, appLanguage)
        val glossaryBlock = if (glossaryTerms.isNotBlank()) {
            "\nKnown names, teams, and domain terms:\n$glossaryTerms\n"
        } else {
            ""
        }

        val transcriptBlock = buildString {
            details.chunks.sortedBy { it.sequenceIndex }.forEach { chunk ->
                val payload = parseChunkExtractionOrNull(chunk.extractedJson)
                val ts = MeetingRepository.formatTimestamp(chunk.startOffsetMillis)
                if (payload != null) {
                    val verbatim = payload.transcript.trim()
                    val notes = payload.summaryNotes.trim()
                    if (verbatim.isNotBlank() || notes.isNotBlank()) {
                        appendLine("[Segment #${chunk.sequenceIndex} | $ts]")
                        if (verbatim.isNotBlank()) appendLine(verbatim) else appendLine(notes)
                        if (notes.isNotBlank() && verbatim.isNotBlank()) {
                            appendLine("Segment notes: $notes")
                        }
                        appendLine()
                    }
                } else if (chunk.transcriptPreview.isNotBlank()) {
                    appendLine("[Segment #${chunk.sequenceIndex} | $ts]")
                    appendLine(chunk.transcriptPreview.trim())
                    appendLine()
                }
            }
        }

        val currentMomBlock = buildString {
            appendLine("Title: ${details.meeting.title}")
            if (details.meeting.location.isNotBlank()) {
                appendLine("Location: ${details.meeting.location}")
            }
            appendLine("Participants: ${details.meeting.participants.joinToString(", ").ifBlank { "(none)" }}")
            appendLine("Agenda:")
            if (details.meeting.agenda.isEmpty()) {
                appendLine("(none)")
            } else {
                details.meeting.agenda.forEach { a -> appendLine("- ${MeetingRepository.stripLeadingListMarker(a)}") }
            }
            appendLine("Overview:")
            appendLine(details.meeting.overview.ifBlank { "(empty)" })
            appendLine("Discussion Topics:")
            if (details.meeting.discussionTopics.isEmpty()) {
                appendLine("(none)")
            } else {
                details.meeting.discussionTopics.forEach { t ->
                    appendLine("- ${MeetingRepository.stripLeadingListMarker(t.topic)}")
                    if (t.summary.isNotBlank()) appendLine("  Summary: ${t.summary}")
                    if (t.outcome.isNotBlank()) appendLine("  Outcome: ${t.outcome}")
                }
            }
            appendLine("Decisions:")
            if (details.meeting.decisions.isEmpty()) {
                appendLine("(none)")
            } else {
                details.meeting.decisions.forEach { d -> appendLine("- ${MeetingRepository.stripLeadingListMarker(d)}") }
            }
            appendLine("Action Items:")
            if (details.actionItems.isEmpty()) {
                appendLine("(none)")
            } else {
                details.actionItems.sortedBy { it.sortOrder }.forEach { a ->
                    appendLine("- ${MeetingRepository.stripLeadingListMarker(a.description)} | owner: ${a.owner} | due: ${a.dueHint}")
                }
            }
            appendLine("Open Issues:")
            if (details.meeting.openIssues.isEmpty()) {
                appendLine("- (none)")
            } else {
                details.meeting.openIssues.forEach { issue -> appendLine("- $issue") }
            }
        }

        return """
            You are editing an existing Minutes of Meeting (MoM) for "${details.meeting.title}" based on the user's instruction.
            You MUST inspect the FULL VERBATIM SEGMENT TRANSCRIPTS below as your primary source of truth to verify, find missing action items/tasks, owners, deadlines, numbers, specs, decisions, or discussion details requested by the user.

            Return ONLY valid JSON matching this exact structure (containing the COMPLETE updated MoM so nothing existing is accidentally dropped):
            {
              "changeSummary": "Ultra-short 4 to 9 word status confirmation only, e.g. 'Penambahan detail pada ikhtisar sudah diterapkan.' or 'Perubahan daftar tugas sudah diterapkan.'",
              "participants": ["Full updated list of participants"],
              "agenda": ["Full updated list of agenda items"],
              "overview": "Full updated executive overview",
              "discussionTopics": [
                {
                  "topic": "Topic heading",
                  "summary": "Concrete detailed synthesis",
                  "outcome": "Topic conclusion or empty string"
                }
              ],
              "decisions": ["Full updated list of decisions"],
              "actionItems": [
                {
                  "description": "Concrete task description",
                  "owner": "Responsible person/team or empty string",
                  "dueHint": "Deadline/timeframe or empty string"
                }
              ],
              "openIssues": ["Full updated list of open issues"]
            }
            $glossaryBlock
            Strict Rules:
            - $langInstruction
            - CHECK TRANSCRIPTS FIRST: Verify every requested addition/correction against the verbatim transcripts below before editing.
            - PRESERVE EXISTING CONTENT: Keep all existing accurate participants, agenda, overview, discussionTopics, decisions, actionItems, and openIssues UNLESS the user explicitly asked to revise or delete them.
            - Do NOT invent facts unsupported by either the transcript or the user's explicit instruction. If the user asks to check the transcript for something that genuinely does not appear in the transcript, keep the existing MoM intact and clearly report that in changeSummary.
            - Do NOT include leading numbers (like "1. ", "01. ") or bullet symbols (like "- ") inside the string items of agenda, decisions, discussionTopics.topic, actionItems.description, or openIssues; the UI numbers them automatically.
            - Do not use em dashes in your writing.
            - Return raw JSON only without markdown fences.

            === PRIMARY SOURCE: FULL VERBATIM SEGMENT TRANSCRIPTS ===
            ${transcriptBlock.ifBlank { "(No verbatim transcript segments available yet.)" }}

            === CURRENT MoM & ACTION ITEMS ===
            $currentMomBlock

            === USER EDIT INSTRUCTION ===
            $userInstruction
        """.trimIndent()
    }

    fun parseAiMomEdit(rawText: String): AiMomEditPayload {
        val cleaned = extractJsonObject(rawText)
        return lenientJson.decodeFromString<AiMomEditPayload>(cleaned)
    }

    fun parseChunkExtraction(rawText: String): ChunkExtractionPayload {
        val cleaned = extractJsonObject(rawText)
        val parsed = runCatching {
            lenientJson.decodeFromString<ChunkExtractionPayload>(cleaned)
        }.getOrElse {
            ChunkExtractionPayload(
                hasSpeech = false,
                transcript = "",
                summaryNotes = rawText.trim().take(1200)
            )
        }
        if (!parsed.hasSpeech) {
            return ChunkExtractionPayload(hasSpeech = false)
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
              "processSteps": ["Ordered high-level steps of the SOP or business flow (concise, concrete)."],
              "workflowMermaid": "Valid Mermaid flowchart TD syntax mapping ALL process flows. If the document involves multiple roles/actors (e.g. Pengendara, Petugas, Admin), group each role in its own subgraph block so flows per role are clearly separated, and connect handoffs across roles with arrows. Use short alphanumeric IDs (U1, U2, P1, A1), quoted labels like U1[\"Buka aplikasi & cari slot\"], decision diamonds like U4{\"Saldo cukup?\"}, and labeled edges like -->|Ya|. Use \\n for newlines and NO markdown fences.",
              "brainstormItems": [
                {
                  "question": "Sharp, specific brainstorming question grounded in this document",
                  "purpose": "Clear 1 to 2 sentence explanation of WHY asking this question matters: what risk, bottleneck, edge case, or business opportunity it uncovers.",
                  "focusArea": "Short 1 to 2 word category tag (e.g. Risiko, Alur UX, Keamanan, Bisnis, Teknis)"
                }
              ],
              "brainstormPrompts": ["Same questions as brainstormItems for backward compatibility"],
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
            - Keep node labels clear and concise (2 to 6 words) so they read cleanly on a mobile or tablet mind map canvas.
            - For workflowMermaid: ALWAYS start with "flowchart TD". When multiple actors/roles exist, create one "subgraph RoleId [\"Nama Role\"]" ... "end" block per role so each role's flow is clearly separated, include key branching conditions with {"..."} diamonds, and connect cross-role handoffs cleanly.
            - For brainstormItems: generate 5 to 8 high-value items; EVERY item MUST include both a concrete question AND a clear purpose explaining why this question should be asked and what impact it has.
            - Ground every step, role, and branch in the actual document; mark brainstorming ideas clearly as ideas/questions.
            - Do NOT include leading numbers (like "1. ") inside processSteps or brainstormItems.question; the UI numbers them automatically.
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
        val cleanedMermaid = parsed.workflowMermaid
            .trim()
            .removePrefix("```mermaid")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val resolvedBrainstormItems = parsed.brainstormItems
            .map {
                it.copy(
                    question = it.question.trim(),
                    purpose = it.purpose.trim(),
                    focusArea = it.focusArea.trim()
                )
            }
            .filter { it.question.isNotEmpty() }
            .ifEmpty {
                parsed.brainstormPrompts
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .map { BrainstormItem(question = it) }
            }
        val resolvedPrompts = resolvedBrainstormItems.map { it.question }
        return parsed.copy(
            suggestedTitle = parsed.suggestedTitle.ifBlank { fallbackTitle },
            workflowMermaid = cleanedMermaid,
            brainstormItems = resolvedBrainstormItems,
            brainstormPrompts = resolvedPrompts,
            mindMapRoot = normalizedRoot
        )
    }

    fun buildAiEditBrainstormingPrompt(
        doc: DocumentBreakdownEntity,
        userInstruction: String,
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
        val currentItems = doc.brainstormItems.ifEmpty {
            doc.brainstormPrompts.map { BrainstormItem(question = it) }
        }
        val currentBlock = buildString {
            if (currentItems.isEmpty()) {
                appendLine("(none yet)")
            } else {
                currentItems.forEachIndexed { idx, item ->
                    appendLine("${idx + 1}. [${item.focusArea.ifBlank { "Umum" }}] ${item.question}")
                    if (item.purpose.isNotBlank()) {
                        appendLine("   Maksud & Tujuan: ${item.purpose}")
                    }
                }
            }
        }
        return """
            You are improving or updating the Brainstorming list for the document "${doc.title}" based on the user's instruction.
            Return ONLY valid JSON matching this exact structure:
            {
              "changeSummary": "Ultra-short 4 to 9 word status confirmation only, e.g. 'Pembaruan pertanyaan brainstorming sudah diterapkan.'",
              "brainstormItems": [
                {
                  "question": "Sharp, concrete brainstorming question grounded in the document",
                  "purpose": "Clear 1 to 2 sentence explanation of WHY this question matters and what risk, gap, or opportunity it uncovers.",
                  "focusArea": "Short 1 to 2 word tag (e.g. Risiko, Alur UX, Keamanan, Bisnis, Teknis)"
                }
              ]
            }
            $glossaryBlock
            Rules:
            - $langInstruction
            - EVERY item in brainstormItems MUST have a clear, substantive purpose explaining why the question is asked.
            - Follow the user's instruction accurately: improve quality, replace generic questions, add targeted questions, or focus on specific roles/risks while keeping valuable existing items unless asked to replace them.
            - Ground questions in the document context below.
            - Do not use em dashes.
            - Return raw JSON only without markdown fences.

            === DOCUMENT CONTEXT ===
            Summary: ${doc.documentSummary.ifBlank { "(empty)" }}
            ${if (doc.workflowMermaid.isNotBlank()) "Workflow:\n${doc.workflowMermaid}\n" else ""}
            ${if (doc.sourceTextExcerpt.isNotBlank()) "Excerpt:\n${doc.sourceTextExcerpt.take(2600)}\n" else ""}

            === CURRENT BRAINSTORMING ITEMS ===
            $currentBlock

            === USER INSTRUCTION ===
            $userInstruction
        """.trimIndent()
    }

    fun parseAiBrainstormEdit(rawText: String): AiBrainstormEditPayload {
        val cleaned = extractJsonObject(rawText)
        val parsed = lenientJson.decodeFromString<AiBrainstormEditPayload>(cleaned)
        return parsed.copy(
            changeSummary = parsed.changeSummary.trim(),
            brainstormItems = parsed.brainstormItems
                .map {
                    it.copy(
                        question = it.question.trim(),
                        purpose = it.purpose.trim(),
                        focusArea = it.focusArea.trim()
                    )
                }
                .filter { it.question.isNotEmpty() }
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
