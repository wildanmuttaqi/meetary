package com.atol.meetary

import com.atol.meetary.data.documents.DocumentReader
import com.atol.meetary.data.local.ActionItemEntity
import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.AudioChunkEntity
import com.atol.meetary.data.local.BrainstormItem
import com.atol.meetary.data.local.DocumentBreakdownEntity
import com.atol.meetary.data.local.MeetingEntity
import com.atol.meetary.data.local.MeetingWithDetails
import com.atol.meetary.data.local.MindMapNode
import com.atol.meetary.data.local.SummaryLanguage
import com.atol.meetary.data.remote.ChunkExtractionPayload
import com.atol.meetary.data.remote.GeminiApiException
import com.atol.meetary.data.remote.GeminiModelCatalog
import com.atol.meetary.data.remote.GeminiModelOption
import com.atol.meetary.data.remote.GeminiPrompts
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.data.repository.ModelLiveUsage
import com.atol.meetary.media.PhotoWatermarkManager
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

    @Test
    fun askMeetingPrompt_prioritizesVerbatimTranscriptOverSummary() {
        val meeting = MeetingEntity(
            id = "m1",
            title = "Nextphone Launch",
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
            overview = "Brief overview without chip detail."
        )
        val chunk = AudioChunkEntity(
            id = "c1",
            meetingId = "m1",
            sequenceIndex = 1,
            filePath = "/tmp/c1.wav",
            startOffsetMillis = 120_000L,
            durationMillis = 120_000L,
            fileSizeBytes = 1000L,
            extractedJson = """{"transcript":"Kita pakai Snapdragon 680 fabrikasi 6 nanometer.","summaryNotes":"Diskusi prosesor."}""",
            updatedAtMillis = 2000L
        )
        val prompt = GeminiPrompts.buildAskMeetingPrompt(
            details = MeetingWithDetails(meeting = meeting, chunks = listOf(chunk), actionItems = emptyList()),
            question = "Prosesor apa yang dipakai?",
            summaryLanguage = SummaryLanguage.ID,
            appLanguage = AppLanguage.ID
        )
        assertTrue(prompt.contains("PRIMARY SOURCE: FULL VERBATIM SEGMENT TRANSCRIPTS"))
        assertTrue(prompt.contains("Snapdragon 680 fabrikasi 6 nanometer"))
        assertTrue(prompt.contains("[Segment #1 | 02:00]"))
        assertFalse(prompt.contains("Brief overview without chip detail."))
    }

    @Test
    fun mediaExtensionResolver_detectsScreenRecordingVideosAndAudioFormats() {
        assertEquals("mp4", AudioImportChunker.resolveExtension("Screenrecorder-2026.mp4", "video/mp4"))
        assertEquals("mkv", AudioImportChunker.resolveExtension("meeting_rec", "video/x-matroska"))
        assertEquals("webm", AudioImportChunker.resolveExtension("videoplayback", "video/webm"))
        assertTrue(AudioImportChunker.isVideoMimeOrExtension("video/mp4", "mp4"))
        assertTrue(AudioImportChunker.isVideoMimeOrExtension("video/x-matroska", "mkv"))
        assertFalse(AudioImportChunker.isVideoMimeOrExtension("audio/mpeg", "mp3"))
    }

    @Test
    fun aiEditPrompt_includesVerbatimTranscriptCurrentMomAndUserInstruction() {
        val meeting = MeetingEntity(
            id = "m2",
            title = "Review Sprint 12",
            location = "Ruang Meeting Lt. 3",
            createdAtMillis = 1000L,
            updatedAtMillis = 2000L,
            overview = "Membahas progres sprint."
        )
        val chunk = AudioChunkEntity(
            id = "c2",
            meetingId = "m2",
            sequenceIndex = 2,
            filePath = "/tmp/c2.wav",
            startOffsetMillis = 240_000L,
            durationMillis = 120_000L,
            fileSizeBytes = 1000L,
            extractedJson = """{"transcript":"Budi tolong revisi desain halaman checkout sebelum Jumat sore ya.","summaryNotes":"Diskusi revisi checkout."}""",
            updatedAtMillis = 2000L
        )
        val existingAction = ActionItemEntity(
            id = "a1",
            meetingId = "m2",
            description = "Deploy staging API",
            owner = "Rina",
            dueHint = "Kamis",
            sortOrder = 0
        )
        val prompt = GeminiPrompts.buildAiEditMeetingPrompt(
            details = MeetingWithDetails(
                meeting = meeting,
                chunks = listOf(chunk),
                actionItems = listOf(existingAction)
            ),
            userInstruction = "Tambahkan tugas Budi revisi UI yang terlewat",
            summaryLanguage = SummaryLanguage.ID,
            appLanguage = AppLanguage.ID
        )
        assertTrue(prompt.contains("PRIMARY SOURCE: FULL VERBATIM SEGMENT TRANSCRIPTS"))
        assertTrue(prompt.contains("Budi tolong revisi desain halaman checkout sebelum Jumat sore"))
        assertTrue(prompt.contains("Deploy staging API"))
        assertTrue(prompt.contains("Ruang Meeting Lt. 3"))
        assertTrue(prompt.contains("Tambahkan tugas Budi revisi UI yang terlewat"))
    }

    @Test
    fun aiEditParser_extractsChangeSummaryAndActionItems() {
        val raw = """
            ```json
            {
              "changeSummary": "Menambahkan tugas Budi revisi desain checkout dari segmen [04:00].",
              "participants": ["Budi", "Rina"],
              "agenda": ["Review Sprint"],
              "overview": "Ringkasan diperbarui.",
              "discussionTopics": [],
              "decisions": ["Rilis Jumat"],
              "actionItems": [
                {"description": "Deploy staging API", "owner": "Rina", "dueHint": "Kamis"},
                {"description": "Revisi desain halaman checkout", "owner": "Budi", "dueHint": "Jumat sore"}
              ],
              "openIssues": []
            }
            ```
        """.trimIndent()
        val parsed = GeminiPrompts.parseAiMomEdit(raw)
        assertTrue(parsed.changeSummary.contains("[04:00]"))
        assertEquals(2, parsed.actionItems.size)
        assertEquals("Budi", parsed.actionItems[1].owner)
    }

    @Test
    fun watermarkMetadataLine_handlesOptionalLocationAndDuration() {
        val withLocation = PhotoWatermarkManager.formatWatermarkMetadataLine(
            location = "Ruang Rapat B",
            timestampText = "25 Des 2026, 20:27",
            durationText = "23:23"
        )
        assertEquals("Ruang Rapat B  ·  25 Des 2026, 20:27  ·  Durasi 23:23", withLocation)

        val withoutLocation = PhotoWatermarkManager.formatWatermarkMetadataLine(
            location = "   ",
            timestampText = "25 Des 2026, 20:27",
            durationText = "08:15"
        )
        assertEquals("25 Des 2026, 20:27  ·  Durasi 08:15", withoutLocation)
    }

    @Test
    fun errorDiagnosis_identifiesRateLimitRootCauseFromLocalUsage() {
        val modelMeta = GeminiModelCatalog.findById("gemini-flash-lite-latest")
        assertEquals(250_000L, GeminiModelOption.parseTpmLimit(modelMeta.tpmLimitLabel))

        val rpdFull = MeetingRepository.formatGeminiErrorDiagnosis(
            error = GeminiApiException(429, "HTTP 429: Quota exceeded"),
            modelId = modelMeta.id,
            usage = ModelLiveUsage(requestsToday = 500, tokensToday = 1_200_000, requestsLastMinute = 2, tokensLastMinute = 8_000),
            modelMeta = modelMeta
        )
        assertTrue(rpdFull.contains("Kuota harian (RPD)"))
        assertTrue(rpdFull.contains("500/500 RPD"))

        val rpmFull = MeetingRepository.formatGeminiErrorDiagnosis(
            error = GeminiApiException(429, "HTTP 429: Rate limit exceeded"),
            modelId = modelMeta.id,
            usage = ModelLiveUsage(requestsToday = 20, tokensToday = 40_000, requestsLastMinute = 15, tokensLastMinute = 25_000),
            modelMeta = modelMeta
        )
        assertTrue(rpmFull.contains("permintaan per menit (RPM)"))
        assertTrue(rpmFull.contains("15/15 RPM"))

        val tpmFull = MeetingRepository.formatGeminiErrorDiagnosis(
            error = GeminiApiException(429, "HTTP 429: Resource exhausted"),
            modelId = modelMeta.id,
            usage = ModelLiveUsage(requestsToday = 10, tokensToday = 280_000, requestsLastMinute = 4, tokensLastMinute = 260_000),
            modelMeta = modelMeta
        )
        assertTrue(tpmFull.contains("token per menit (TPM)"))

        val highDemand503 = MeetingRepository.formatGeminiErrorDiagnosis(
            error = GeminiApiException(503, "HTTP 503: This model is currently experiencing high demand."),
            modelId = modelMeta.id,
            usage = ModelLiveUsage(requestsToday = 14, tokensToday = 53_510, requestsLastMinute = 1, tokensLastMinute = 4_200),
            modelMeta = modelMeta
        )
        assertTrue(highDemand503.contains("HTTP 503"))
        assertTrue(highDemand503.contains("bukan kuota Anda habis"))
        assertTrue(highDemand503.contains("14/500 RPD"))
    }

    @Test
    fun conciseAiEditNotification_summarizesExactChangedSectionsBriefly() {
        val baseMeeting = MeetingEntity(
            id = "m9",
            title = "Sync",
            createdAtMillis = 1000L,
            updatedAtMillis = 1000L,
            overview = "Lama"
        )
        val details = MeetingWithDetails(
            meeting = baseMeeting,
            chunks = emptyList(),
            actionItems = emptyList()
        )
        val onlyOverview = MeetingRepository.buildConciseAiEditNotification(
            previous = details,
            updatedMeeting = baseMeeting.copy(overview = "Baru lebih lengkap"),
            updatedActions = emptyList()
        )
        assertEquals("Perubahan ikhtisar sudah diterapkan.", onlyOverview)

        val addedTask = MeetingRepository.buildConciseAiEditNotification(
            previous = details,
            updatedMeeting = baseMeeting,
            updatedActions = listOf(
                ActionItemEntity(id = "t1", meetingId = "m9", description = "Revisi UI", owner = "Budi")
            )
        )
        assertEquals("Perubahan penambahan 1 tugas sudah diterapkan.", addedTask)
    }

    @Test
    fun brainstormAiEdit_parsesQuestionsWithPurposeAndFocusArea() {
        val doc = DocumentBreakdownEntity(
            id = "d1",
            title = "PRD SmartPark",
            documentSummary = "Aplikasi parkir pintar.",
            brainstormItems = listOf(
                BrainstormItem(question = "Bagaimana jika offline?", purpose = "Menjaga gate tetap berfungsi.", focusArea = "Risiko")
            ),
            createdAtMillis = 1000L,
            updatedAtMillis = 1000L
        )
        val prompt = GeminiPrompts.buildAiEditBrainstormingPrompt(
            doc = doc,
            userInstruction = "Tambahkan pertanyaan soal keamanan QR",
            summaryLanguage = SummaryLanguage.ID,
            appLanguage = AppLanguage.ID
        )
        assertTrue(prompt.contains("PRD SmartPark"))
        assertTrue(prompt.contains("Maksud & Tujuan"))
        assertTrue(prompt.contains("Tambahkan pertanyaan soal keamanan QR"))

        val parsed = GeminiPrompts.parseAiBrainstormEdit(
            """
            {
              "changeSummary": "Pertanyaan keamanan QR ditambahkan.",
              "brainstormItems": [
                {
                  "question": "Bagaimana mencegah penyalahgunaan screenshot QR di gate keluar?",
                  "purpose": "Mencegah kecurangan tarif dan memastikan validasi sesi parkir akurat.",
                  "focusArea": "Keamanan"
                }
              ]
            }
            """.trimIndent()
        )
        assertEquals(1, parsed.brainstormItems.size)
        assertEquals("Keamanan", parsed.brainstormItems[0].focusArea)
        assertTrue(parsed.brainstormItems[0].purpose.contains("kecurangan"))
    }

    @Test
    fun antiHallucination_rejectsNoSpeechAndSilentChunkPayloads() {
        val prompt = GeminiPrompts.buildChunkExtractionPrompt(
            meetingTitle = "Rapat",
            chunkIndex = 1,
            startOffsetFormatted = "00:00",
            summaryLanguage = SummaryLanguage.ID,
            appLanguage = AppLanguage.ID
        )
        assertTrue(prompt.contains("hasSpeech"))
        assertTrue(prompt.contains("CRITICAL ANTI-HALLUCINATION RULES"))

        val parsedNoSpeech = GeminiPrompts.parseChunkExtraction(
            """
            {
              "hasSpeech": false,
              "transcript": "Rapat SmartBudget palsu",
              "summaryNotes": "Halusinasi",
              "participants": ["Tim Marketing"]
            }
            """.trimIndent()
        )
        assertFalse(parsedNoSpeech.hasSpeech)
        assertEquals("", parsedNoSpeech.transcript)
        assertTrue(parsedNoSpeech.participants.isEmpty())
        assertFalse(MeetingRepository.isMeaningfulChunkExtract(parsedNoSpeech))

        assertFalse(
            MeetingRepository.isMeaningfulChunkExtract(
                ChunkExtractionPayload(hasSpeech = true, transcript = "[hening] (noise)", summaryNotes = "Tidak ada suara")
            )
        )
        assertFalse(
            MeetingRepository.isMeaningfulChunkExtract(
                ChunkExtractionPayload(hasSpeech = true, transcript = "Tidak terdengar percakapan pada audio.", summaryNotes = "")
            )
        )
        assertTrue(
            MeetingRepository.isMeaningfulChunkExtract(
                ChunkExtractionPayload(
                    hasSpeech = true,
                    transcript = "Kita sepakat menunda rilis modul pembayaran sampai hari Jumat.",
                    summaryNotes = "Rilis modul pembayaran ditunda sampai Jumat."
                )
            )
        )
    }

    @Test
    fun documentReader_sanitizesSourceFileNamesSafely() {
        assertEquals("SOP_Onboarding_2026.pdf", DocumentReader.sanitizeFileName("SOP/Onboarding:2026.pdf"))
        assertEquals("document.txt", DocumentReader.sanitizeFileName("   ...   "))
    }

    @Test
    fun stripLeadingListMarker_removesRepeatedNumberingWithoutCorruptingVersionsOrYears() {
        assertEquals(
            "Pengenalan AI di Bulan Desember",
            MeetingRepository.stripLeadingListMarker("1. 1. Pengenalan AI di Bulan Desember")
        )
        assertEquals(
            "Paradigma Software 3.0",
            MeetingRepository.stripLeadingListMarker("02) - Paradigma Software 3.0")
        )
        assertEquals(
            "2026 Roadmap Produk",
            MeetingRepository.stripLeadingListMarker("2026 Roadmap Produk")
        )
        assertEquals(
            "3.0 Architecture Update",
            MeetingRepository.stripLeadingListMarker("3.0 Architecture Update")
        )
    }

    @Test
    fun mindMapTreeHelpers_findCountAndRemoveNodesSafely() {
        val tree = MindMapNode(
            id = "root",
            label = "KAK",
            children = listOf(
                MindMapNode(
                    id = "n1",
                    label = "Alur Pelaporan",
                    children = listOf(
                        MindMapNode(id = "n1_1", label = "Upload Bukti SISPEMA")
                    )
                ),
                MindMapNode(id = "u_idea", label = "Bagaimana jika sistem SISPEMA down?")
            )
        )
        assertEquals(3, MeetingRepository.countDescendants(tree))
        assertEquals(1, MeetingRepository.countDescendants(tree.children[0]))
        assertEquals("u_idea", MeetingRepository.findNodeIdByLabel(tree, "Bagaimana jika sistem SISPEMA down?"))

        val (afterDelete, removed) = MeetingRepository.removeNodeFromTree(tree, "u_idea")
        assertTrue(removed)
        assertEquals(1, afterDelete.children.size)
        assertEquals(null, MeetingRepository.findNodeIdByLabel(afterDelete, "Bagaimana jika sistem SISPEMA down?"))
    }
}
