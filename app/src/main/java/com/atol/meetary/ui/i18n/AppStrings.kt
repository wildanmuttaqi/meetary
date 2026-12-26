package com.atol.meetary.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.MeetingTemplate

// Interface + object implementations avoid the 255-register DEX constructor limit on ART.
@Immutable
interface AppStrings {
    val appName: String
    val homeTitle: String
    val homeSubtitle: String
    val searchPlaceholder: String
    val clearSearch: String
    val startRecordingCta: String
    val importAudioCta: String
    val importingAudioLabel: String
    val openTasksLabel: String
    val allProjectsChip: String
    val resumeRecordingBanner: String
    val openActiveSession: String
    val apiKeyMissingTitle: String
    val apiKeyMissingBody: String
    val configureApiKeyCta: String
    val emptyMeetingsTitle: String
    val emptyMeetingsBody: String
    val emptySearchTitle: String
    val emptySearchBody: String
    val loadingArchive: String
    val settingsLabel: String
    val toggleThemeLabel: String
    val statusRecording: String
    val statusFinalizing: String
    val statusCompleted: String
    val statusAttention: String
    val chunksCountLabel: (done: Int, total: Int) -> String
    val actionsCountLabel: (done: Int, total: Int) -> String

    val openTasksTitle: String
    val openTasksEmptyTitle: String
    val openTasksEmptyBody: String
    val addToCalendarCta: String
    val setReminderCta: String
    val clearReminderCta: String
    val reminderDialogTitle: String
    val reminderIn1Hour: String
    val reminderIn3Hours: String
    val reminderTomorrowMorning: String
    val reminderScheduledSnackbar: String
    val reminderClearedSnackbar: String

    val recordScreenTitle: String
    val meetingTitleLabel: String
    val meetingTitleHint: String
    val projectTagLabel: String
    val projectTagHint: String
    val templateLabel: String
    val templateName: (MeetingTemplate) -> String
    val micPermissionTitle: String
    val micPermissionBody: String
    val grantMicPermissionCta: String
    val readyToRecordHint: (chunkMinutes: Int) -> String
    val beginCaptureCta: String
    val pauseCta: String
    val resumeCta: String
    val sendChunkNowCta: String
    val stopAndSummarizeCta: String
    val markMomentCta: String
    val bookmarkDialogTitle: String
    val bookmarkNoteHint: String
    val bookmarksTitle: String
    val activeChunkProgress: (index: Int, elapsed: String, target: String) -> String
    val liveChunkFeedTitle: String
    val liveChunkFeedEmpty: String
    val recordingPausedState: String
    val recordingActiveState: String
    val apiKeyWarningDuringRecord: String

    val detailBackLabel: String
    val detailLoading: String
    val detailNotFoundTitle: String
    val detailNotFoundBody: String
    val returnHomeCta: String
    val moreActionsLabel: String
    val tabSummary: String
    val tabTranscript: String
    val tabAsk: String
    val tabSegments: String
    val overviewSectionTitle: String
    val momParticipantsTitle: String
    val momAgendaTitle: String
    val momDiscussionTitle: String
    val momOutcomeLabel: String
    val momOpenIssuesTitle: String
    val editParticipantsCta: String
    val editParticipantsHelper: String
    val editAgendaCta: String
    val editAgendaHelper: String
    val editOpenIssuesCta: String
    val editOpenIssuesHelper: String
    val decisionsSectionTitle: String
    val actionItemsSectionTitle: String
    val chunksSectionTitle: String
    val finalizingBannerTitle: String
    val finalizingBannerBody: String
    val attentionBannerTitle: String
    val retryAllCta: String
    val regenerateSummaryCta: String
    val noDecisionsText: String
    val noActionItemsText: String
    val copySummaryCta: String
    val shareSummaryCta: String
    val exportMarkdownCta: String
    val exportPdfCta: String
    val sharePdfCta: String
    val exportedSnackbar: String
    val renameMeetingCta: String
    val editProjectTagCta: String
    val changeTemplateCta: String
    val deleteMeetingCta: String
    val editOverviewCta: String
    val editDecisionsCta: String
    val editDecisionsHelper: String
    val addActionItemCta: String
    val actionDescLabel: String
    val actionOwnerLabel: String
    val actionDueLabel: String
    val deleteItemLabel: String
    val copiedSnackbar: String
    val deleteDialogTitle: String
    val deleteDialogBody: String
    val cancelLabel: String
    val confirmDeleteLabel: String
    val saveLabel: String
    val renameDialogTitle: String
    val chunkStatusQueued: String
    val chunkStatusProcessing: String
    val chunkStatusDone: String
    val chunkStatusFailed: String
    val chunkStatusSkippedSilent: String
    val retryChunkCta: String
    val processSilentChunkCta: String
    val playChunkLabel: String
    val pauseChunkLabel: String
    val segmentLabel: (index: Int, offset: String) -> String
    val tokensUsedLabel: (total: Int) -> String

    val transcriptSearchPlaceholder: String
    val transcriptEmptyTitle: String
    val transcriptEmptyBody: String
    val askPlaceholder: String
    val askSendCta: String
    val askEmptyTitle: String
    val askEmptyBody: String
    val askThinkingLabel: String

    val settingsTitle: String
    val apiSectionTitle: String
    val apiSectionHelper: String
    val apiKeyFieldLabel: String
    val apiKeyFieldHint: String
    val apiKeySavedStatus: (masked: String) -> String
    val apiKeyNotSetStatus: String
    val saveApiKeyCta: String
    val clearApiKeyCta: String
    val testConnectionCta: String
    val testingConnectionLabel: String
    val connectionSuccessLabel: (model: String) -> String
    val connectionFailedLabel: (reason: String) -> String
    val apiKeySavedSnackbar: String
    val apiKeyClearedSnackbar: String
    val showKeyLabel: String
    val hideKeyLabel: String

    val modelSectionTitle: String
    val modelDropdownLabel: String
    val syncModelsCta: String
    val syncingModelsLabel: String
    val modelsSyncedStatus: (count: Int) -> String
    val rateLimitUsageLabel: (todayCount: Int, rpdLimit: Int?, minuteCount: Int, rpmLimit: Int?) -> String
    val rateLimitTokenUsageLabel: (minuteTokens: Long, tpmLabel: String, todayTokens: Long) -> String
    val rateLimitDisclaimer: String
    val customModelLabel: String
    val applyModelCta: String
    val defaultTemplateSectionTitle: String
    val chunkSectionTitle: String
    val chunkSectionHelper: String
    val minutesUnit: (min: Int) -> String
    val skipSilentTitle: String
    val skipSilentSubtitle: String
    val glossarySectionTitle: String
    val glossaryHelper: String
    val glossaryHint: String
    val saveGlossaryCta: String
    val glossarySavedSnackbar: String
    val basePromptSectionTitle: String
    val basePromptHelper: String
    val saveBasePromptCta: String
    val resetBasePromptCta: String
    val basePromptSavedSnackbar: String
    val basePromptResetSnackbar: String
    val tokenUsageSectionTitle: String
    val tokenUsageMonthLabel: String
    val tokenUsageAllTimeLabel: String
    val tokenUsageSummary: (total: Long, prompt: Long, output: Long, calls: Int) -> String
    val tokenUsageEmpty: String
    val languageSectionTitle: String
    val uiLanguageLabel: String
    val summaryLanguageLabel: String
    val summaryLangFollowUi: String
    val summaryLangIndonesian: String
    val summaryLangEnglish: String
    val summaryLangAuto: String
    val appearanceSectionTitle: String
    val themeSystem: String
    val themeLight: String
    val themeDark: String
    val storageSectionTitle: String
    val keepAudioTitle: String
    val keepAudioSubtitle: String
    val privacyBackupSectionTitle: String
    val biometricLockTitle: String
    val biometricLockSubtitle: String
    val biometricUnavailableNote: String
    val biometricPromptTitle: String
    val biometricPromptSubtitle: String
    val unlockAppCta: String
    val backupExportCta: String
    val backupRestoreCta: String
    val backupPassphraseExportTitle: String
    val backupPassphraseRestoreTitle: String
    val backupPassphraseLabel: String
    val backupPassphraseHint: String
    val backupPassphraseTooShort: String
    val backupExportSuccess: (count: Int) -> String
    val backupRestoreSuccess: (count: Int) -> String

    val navMeetings: String
    val navDocuments: String
    val navProjects: String
    val uploadDocumentCta: String
    val pasteTextShortCta: String
    val importShortCta: String
    val analyzingDocumentLabel: String
    val emptyDocumentsTitle: String
    val emptyDocumentsBody: String
    val documentNotFoundTitle: String
    val documentNotFoundBody: String
    val documentAnalysisFailedTitle: String
    val docStatusAnalyzing: String
    val mindMapBranchesCount: (count: Int) -> String
    val tabMindMap: String
    val tabWorkflowSop: String
    val tabBrainstorm: String
    val mindMapCanvasMode: String
    val mindMapOutlineMode: String
    val mindMapCanvasHint: String
    val mindMapZoomIn: String
    val mindMapZoomOut: String
    val mindMapResetView: String
    val mindMapFullscreenCta: String
    val workflowDiagramMode: String
    val workflowMermaidCodeMode: String
    val workflowListMode: String
    val copyMermaidCta: String
    val copiedMermaidSnackbar: String
    val regenerateWorkflowCta: String
    val workflowDiagramHint: String
    val addNodeShortCta: String
    val addBrainstormNodeTitle: String
    val mindMapNodeLabel: String
    val mindMapNodeNote: String
    val workflowStepsTitle: String
    val brainstormPromptsTitle: String
    val brainstormPurposeLabel: String
    val brainstormEditAiCta: String
    val brainstormEditDialogTitle: String
    val brainstormEditDialogHelper: String
    val brainstormEditPlaceholder: String
    val brainstormQuickImproveChip: String
    val brainstormQuickRiskChip: String
    val brainstormQuickReplaceChip: String
    val brainstormApplyingLabel: String
    val addToMindMapCta: String
    val addedToMindMapSnackbar: String
    val pasteDocumentDialogTitle: String
    val documentTitleLabel: String
    val documentTitleHint: String
    val documentBodyLabel: String
    val documentBodyHint: String
    val analyzeDocumentCta: String
    val deleteDocumentCta: String
    val deleteDocumentDialogTitle: String
    val deleteDocumentDialogBody: String
    val assignProjectCta: String
    val standaloneOption: String
    val createProjectCta: String
    val createProjectTitle: String
    val editProjectTitle: String
    val projectNameLabel: String
    val projectDescLabel: String
    val emptyProjectsTitle: String
    val emptyProjectsBody: String
    val projectNotFoundTitle: String
    val projectNotFoundBody: String
    val deleteProjectDialogTitle: String
    val deleteProjectDialogBody: String
    val recordInProjectCta: String
    val projectMeetingsEmptyTitle: String
    val projectMeetingsEmptyBody: String
    val projectMeetingsCount: (count: Int) -> String
    val projectDocumentsCount: (count: Int) -> String

    // Batch selection & delete
    val selectedCountLabel: (count: Int) -> String
    val selectAllLabel: String
    val deselectAllLabel: String
    val batchDeleteMeetingsTitle: (count: Int) -> String
    val batchDeleteMeetingsBody: String
    val batchDeleteDocumentsTitle: (count: Int) -> String
    val batchDeleteDocumentsBody: String
    val batchDeleteProjectsTitle: (count: Int) -> String
    val batchDeleteProjectsBody: String
    val batchDeletedSnackbar: (count: Int) -> String

    // Meeting location (optional)
    val meetingLocationLabel: String
    val meetingLocationHint: String
    val editLocationCta: String

    // AI Assistant Editor (transcript-grounded)
    val aiEditButtonLabel: String
    val aiEditDialogTitle: String
    val aiEditDialogHelper: String
    val aiEditInputPlaceholder: String
    val aiEditQuickTasksChip: String
    val aiEditQuickDetailsChip: String
    val aiEditQuickDecisionsChip: String
    val aiEditApplyCta: String
    val aiEditApplyingLabel: String

    // Meeting photos & watermark
    val photosSectionTitle: String
    val photosWatermarkHint: String
    val addPhotoGalleryCta: String
    val addPhotoCameraCta: String
    val photosEmptyHint: String
    val photoAddedSnackbar: String
    val photoDeleteCta: String
    val photoPreviewTitle: String

    // v1.10.0: Open source document, template-first audio import, compact sticky bar
    val openSourceFileCta: String
    val noAppToOpenFileError: String
    val importTemplateSheetTitle: String
    val importTemplateSheetSubtitle: String
    val importTemplateContinueCta: String
    val templateDescription: (MeetingTemplate) -> String
    val compactRecordShortCta: String
    val compactUploadShortCta: String
    val searchDocumentsPlaceholder: String

    // v1.11.0: Mind Map & Brainstorming delete actions
    val removeFromMindMapCta: String
    val removedFromMindMapSnackbar: String
    val deleteMindMapNodeCta: String
    val deleteMindMapBranchTitle: String
    val deleteMindMapBranchBody: (childCount: Int) -> String
    val deletedMindMapNodeSnackbar: String
    val deleteBrainstormItemCta: String
    val deletedBrainstormItemSnackbar: String
}

@Immutable
object IndonesianStrings : AppStrings {
    override val appName = "Meetary"
    override val homeTitle = "Meetary"
    override val homeSubtitle = "Ringkasan rapat terstruktur per segmen audio"
    override val searchPlaceholder = "Cari judul, ikhtisar, keputusan, atau tag"
    override val clearSearch = "Hapus pencarian"
    override val startRecordingCta = "Mulai Rekam Rapat"
    override val importAudioCta = "Impor file audio"
    override val importingAudioLabel = "Memecah dan mengimpor audio..."
    override val openTasksLabel = "Tugas terbuka"
    override val allProjectsChip = "Semua"
    override val resumeRecordingBanner = "Perekaman sedang berlangsung"
    override val openActiveSession = "Buka Sesi"
    override val apiKeyMissingTitle = "Kunci API Google AI Studio belum diisi"
    override val apiKeyMissingBody = "Masukkan API key di Pengaturan agar segmen audio rapat dapat dikirim ke Gemini dan diringkas."
    override val configureApiKeyCta = "Atur Kunci API"
    override val emptyMeetingsTitle = "Belum ada catatan rapat"
    override val emptyMeetingsBody = "Rekam rapat dari mikrofon atau impor file audio. Audio akan dipotong otomatis tiap beberapa menit, dikirim di latar belakang, lalu digabung menjadi ikhtisar, keputusan, dan daftar tugas."
    override val emptySearchTitle = "Tidak ada rapat yang cocok"
    override val emptySearchBody = "Coba kata kunci lain atau ubah filter proyek."
    override val loadingArchive = "Memuat arsip rapat..."
    override val settingsLabel = "Pengaturan"
    override val toggleThemeLabel = "Ganti tema terang atau gelap"
    override val statusRecording = "Merekam"
    override val statusFinalizing = "Menyusun ringkasan"
    override val statusCompleted = "Selesai"
    override val statusAttention = "Perlu perhatian"
    override val chunksCountLabel: (done: Int, total: Int) -> String = { done, total -> "$done/$total segmen" }
    override val actionsCountLabel: (done: Int, total: Int) -> String = { done, total -> "$done/$total tugas" }

    override val openTasksTitle = "Tugas Belum Selesai"
    override val openTasksEmptyTitle = "Semua tugas sudah beres"
    override val openTasksEmptyBody = "Action items yang belum dicentang dari seluruh rapat akan dikumpulkan di sini."
    override val addToCalendarCta = "Kalender"
    override val setReminderCta = "Pengingat"
    override val clearReminderCta = "Hapus Pengingat"
    override val reminderDialogTitle = "Atur pengingat tugas"
    override val reminderIn1Hour = "1 jam lagi"
    override val reminderIn3Hours = "3 jam lagi"
    override val reminderTomorrowMorning = "Besok pukul 09:00"
    override val reminderScheduledSnackbar = "Pengingat tugas dijadwalkan."
    override val reminderClearedSnackbar = "Pengingat tugas dibatalkan."

    override val recordScreenTitle = "Sesi Rekaman"
    override val meetingTitleLabel = "Judul rapat (opsional)"
    override val meetingTitleHint = "Contoh: Sinkronisasi Produk Q3"
    override val projectTagLabel = "Tag / proyek (opsional)"
    override val projectTagHint = "Contoh: Mobile App, Klien A"
    override val templateLabel = "Template ringkasan"
    override val templateName: (MeetingTemplate) -> String = { t ->
        when (t) {
            MeetingTemplate.GENERAL -> "Rapat Umum"
            MeetingTemplate.STANDUP -> "Daily Standup"
            MeetingTemplate.INTERVIEW -> "Wawancara"
            MeetingTemplate.CLIENT -> "Rapat Klien"
            MeetingTemplate.LECTURE -> "Kuliah / Seminar"
        }
    }
    override val micPermissionTitle = "Izin mikrofon diperlukan"
    override val micPermissionBody = "Meetary membutuhkan akses mikrofon untuk merekam rapat dan membagi audio menjadi segmen ringkas."
    override val grantMicPermissionCta = "Izinkan Mikrofon"
    override val readyToRecordHint: (chunkMinutes: Int) -> String = { min -> "Audio dipotong otomatis setiap $min menit dan dikirim ke Gemini di latar belakang." }
    override val beginCaptureCta = "Mulai Merekam"
    override val pauseCta = "Jeda"
    override val resumeCta = "Lanjutkan"
    override val sendChunkNowCta = "Kirim Segmen"
    override val stopAndSummarizeCta = "Hentikan & Ringkas"
    override val markMomentCta = "Tandai Momen"
    override val bookmarkDialogTitle = "Tandai momen penting"
    override val bookmarkNoteHint = "Catatan singkat (opsional, misal: Keputusan harga)"
    override val bookmarksTitle = "Momen Ditandai"
    override val activeChunkProgress: (index: Int, elapsed: String, target: String) -> String = { idx, elapsed, target -> "Segmen #$idx  $elapsed / $target" }
    override val liveChunkFeedTitle = "Antrean Segmen Audio"
    override val liveChunkFeedEmpty = "Segmen pertama sedang direkam dan akan muncul di sini saat dikirim ke Gemini."
    override val recordingPausedState = "Dijeda"
    override val recordingActiveState = "Merekam aktif"
    override val apiKeyWarningDuringRecord = "Kunci API belum diisi. Audio tetap direkam lokal dan bisa dikirim ulang setelah API key disimpan."

    override val detailBackLabel = "Kembali"
    override val detailLoading = "Membuka catatan rapat..."
    override val detailNotFoundTitle = "Catatan rapat tidak ditemukan"
    override val detailNotFoundBody = "Rapat ini mungkin sudah dihapus dari perangkat."
    override val returnHomeCta = "Kembali ke Daftar"
    override val moreActionsLabel = "Menu lainnya"
    override val tabSummary = "Ringkasan"
    override val tabTranscript = "Transkrip"
    override val tabAsk = "Tanya Rapat"
    override val tabSegments = "Segmen"
    override val overviewSectionTitle = "Ikhtisar"
    override val momParticipantsTitle = "Peserta"
    override val momAgendaTitle = "Agenda"
    override val momDiscussionTitle = "Pembahasan per Topik"
    override val momOutcomeLabel = "Kesimpulan:"
    override val momOpenIssuesTitle = "Isu Terbuka / Parking Lot"
    override val editParticipantsCta = "Ubah Peserta MoM"
    override val editParticipantsHelper = "Pisahkan nama peserta per baris atau koma."
    override val editAgendaCta = "Ubah Agenda MoM"
    override val editAgendaHelper = "Tulis satu agenda per baris."
    override val editOpenIssuesCta = "Ubah Isu Terbuka"
    override val editOpenIssuesHelper = "Tulis satu isu atau catatan tunda per baris."
    override val decisionsSectionTitle = "Keputusan Utama"
    override val actionItemsSectionTitle = "Action Items"
    override val chunksSectionTitle = "Segmen Audio"
    override val finalizingBannerTitle = "Menyusun ringkasan akhir"
    override val finalizingBannerBody = "Segmen audio yang tersisa sedang diproses dan digabung menjadi ringkasan terstruktur."
    override val attentionBannerTitle = "Sebagian segmen gagal diproses"
    override val retryAllCta = "Coba Ulang Semua"
    override val regenerateSummaryCta = "Susun Ulang Ringkasan"
    override val noDecisionsText = "Tidak ada keputusan eksplisit yang tercatat pada rapat ini."
    override val noActionItemsText = "Tidak ada daftar tugas yang tercatat pada rapat ini."
    override val copySummaryCta = "Salin"
    override val shareSummaryCta = "Bagikan"
    override val exportMarkdownCta = "Ekspor Markdown (.md)"
    override val exportPdfCta = "Simpan PDF Editorial"
    override val sharePdfCta = "Bagikan / Buka PDF"
    override val exportedSnackbar = "File berhasil diekspor."
    override val renameMeetingCta = "Ubah Judul"
    override val editProjectTagCta = "Ubah Tag Proyek"
    override val changeTemplateCta = "Ubah Template & Susun Ulang"
    override val deleteMeetingCta = "Hapus Rapat"
    override val editOverviewCta = "Ubah"
    override val editDecisionsCta = "Ubah"
    override val editDecisionsHelper = "Tulis satu keputusan per baris."
    override val addActionItemCta = "Tambah Tugas"
    override val actionDescLabel = "Deskripsi tugas"
    override val actionOwnerLabel = "PIC (opsional)"
    override val actionDueLabel = "Tenggat (opsional)"
    override val deleteItemLabel = "Hapus tugas"
    override val copiedSnackbar = "Ringkasan disalin ke clipboard."
    override val deleteDialogTitle = "Hapus catatan rapat?"
    override val deleteDialogBody = "Ringkasan, daftar tugas, riwayat tanya jawab, dan sisa file segmen audio untuk rapat ini akan dihapus permanen."
    override val cancelLabel = "Batal"
    override val confirmDeleteLabel = "Hapus"
    override val saveLabel = "Simpan"
    override val renameDialogTitle = "Ubah judul rapat"
    override val chunkStatusQueued = "Antre"
    override val chunkStatusProcessing = "Diproses"
    override val chunkStatusDone = "Selesai"
    override val chunkStatusFailed = "Gagal"
    override val chunkStatusSkippedSilent = "Hening (dilewati)"
    override val retryChunkCta = "Coba Ulang"
    override val processSilentChunkCta = "Tetap Proses"
    override val playChunkLabel = "Putar audio segmen"
    override val pauseChunkLabel = "Jeda audio segmen"
    override val segmentLabel: (index: Int, offset: String) -> String = { idx, offset -> "Segmen #$idx ($offset)" }
    override val tokensUsedLabel: (total: Int) -> String = { total -> "$total token" }

    override val transcriptSearchPlaceholder = "Cari kata di dalam transkrip"
    override val transcriptEmptyTitle = "Belum ada transkrip"
    override val transcriptEmptyBody = "Transkrip per segmen akan muncul setelah segmen audio selesai diproses Gemini."
    override val askPlaceholder = "Tanyakan sesuatu tentang rapat ini..."
    override val askSendCta = "Tanya"
    override val askEmptyTitle = "Tanya isi rapat ini"
    override val askEmptyBody = "Ajukan pertanyaan spesifik mengenai keputusan, alasan, atau detail yang dibahas di segmen rekaman."
    override val askThinkingLabel = "Mencari jawaban dari catatan rapat..."

    override val settingsTitle = "Pengaturan"
    override val apiSectionTitle = "Google AI Studio API Key"
    override val apiSectionHelper = "Kunci disimpan terenkripsi lokal memakai Android Keystore dan dikirim langsung dari perangkat ke endpoint Gemini."
    override val apiKeyFieldLabel = "API Key"
    override val apiKeyFieldHint = "Tempel kunci AIza..."
    override val apiKeySavedStatus: (masked: String) -> String = { masked -> "Tersimpan terenkripsi: $masked" }
    override val apiKeyNotSetStatus = "Belum ada kunci API tersimpan"
    override val saveApiKeyCta = "Simpan Kunci"
    override val clearApiKeyCta = "Hapus Kunci"
    override val testConnectionCta = "Uji Koneksi"
    override val testingConnectionLabel = "Menguji koneksi..."
    override val connectionSuccessLabel: (model: String) -> String = { model -> "Terhubung ke $model" }
    override val connectionFailedLabel: (reason: String) -> String = { reason -> "Koneksi gagal: $reason" }
    override val apiKeySavedSnackbar = "Kunci API disimpan terenkripsi."
    override val apiKeyClearedSnackbar = "Kunci API dihapus dari perangkat."
    override val showKeyLabel = "Tampilkan kunci API"
    override val hideKeyLabel = "Sembunyikan kunci API"

    override val modelSectionTitle = "Model Gemini & Rate Limit"
    override val modelDropdownLabel = "Pilih model aktif"
    override val syncModelsCta = "Muat Model dari AI Studio"
    override val syncingModelsLabel = "Memuat daftar model..."
    override val modelsSyncedStatus: (count: Int) -> String = { count -> "$count model aktif dimuat dari akun AI Studio." }
    override val rateLimitUsageLabel: (todayCount: Int, rpdLimit: Int?, minuteCount: Int, rpmLimit: Int?) -> String = { today, rpd, minute, rpm ->
        val rpdText = if (rpd != null) "$today/$rpd RPD" else "$today req hari ini"
        val rpmText = if (rpm != null) "$minute/$rpm RPM" else "$minute req/mnt"
        "Realtime lokal: $rpdText  |  $rpmText"
    }
    override val rateLimitTokenUsageLabel: (minuteTokens: Long, tpmLabel: String, todayTokens: Long) -> String = { minTok, tpmLabel, todayTok ->
        "Token: $minTok / $tpmLabel (mnt ini)  |  $todayTok token hari ini"
    }
    override val rateLimitDisclaimer = "Acuan batas Free Tier per proyek. Kuota pasti mengikuti dashboard Google AI Studio."
    override val customModelLabel = "Atau masukkan ID model kustom"
    override val applyModelCta = "Pakai Model"
    override val defaultTemplateSectionTitle = "Template Ringkasan Bawaan"
    override val chunkSectionTitle = "Durasi Segmen Audio"
    override val chunkSectionHelper = "Durasi lebih pendek membuat pengiriman lebih cepat dan aman saat sinyal kurang stabil."
    override val minutesUnit: (min: Int) -> String = { min -> "$min menit" }
    override val skipSilentTitle = "Lewati segmen hening otomatis"
    override val skipSilentSubtitle = "Hemat kuota token dengan tidak mengirim segmen yang tidak memiliki suara percakapan."
    override val glossarySectionTitle = "Kamus Istilah & Nama Peserta"
    override val glossaryHelper = "Masukkan nama tim, proyek, atau singkatan (pisahkan koma atau baris baru) agar ejaan di transkrip lebih tepat."
    override val glossaryHint = "Contoh: Meetary, ATOL, Budi Santoso, API v2"
    override val saveGlossaryCta = "Simpan Kamus"
    override val glossarySavedSnackbar = "Kamus istilah disimpan."
    override val basePromptSectionTitle = "Base Prompt Ringkasan (Lintas Model AI)"
    override val basePromptHelper = "Dikirim sebagai system_instruction ke semua model Gemini (Flash-Lite, Flash, Pro) agar standar kelengkapan poin, angka, spesifikasi, dan struktur MoM tetap konsisten."
    override val saveBasePromptCta = "Simpan Base Prompt"
    override val resetBasePromptCta = "Reset Default"
    override val basePromptSavedSnackbar = "Base prompt disimpan."
    override val basePromptResetSnackbar = "Base prompt dikembalikan ke default."
    override val tokenUsageSectionTitle = "Pemakaian Token Gemini"
    override val tokenUsageMonthLabel = "Bulan ini"
    override val tokenUsageAllTimeLabel = "Total tersimpan"
    override val tokenUsageSummary: (total: Long, prompt: Long, output: Long, calls: Int) -> String = { total, prompt, output, calls -> "$total token ($prompt input, $output output, $calls permintaan)" }
    override val tokenUsageEmpty = "Belum ada pemakaian token tercatat."
    override val languageSectionTitle = "Bahasa"
    override val uiLanguageLabel = "Bahasa antarmuka"
    override val summaryLanguageLabel = "Bahasa hasil ringkasan"
    override val summaryLangFollowUi = "Ikuti bahasa UI"
    override val summaryLangIndonesian = "Indonesia"
    override val summaryLangEnglish = "English"
    override val summaryLangAuto = "Ikuti bahasa rapat"
    override val appearanceSectionTitle = "Tampilan"
    override val themeSystem = "Sistem"
    override val themeLight = "Terang"
    override val themeDark = "Gelap"
    override val storageSectionTitle = "Penyimpanan Audio"
    override val keepAudioTitle = "Simpan file audio setelah ringkasan selesai"
    override val keepAudioSubtitle = "Aktifkan jika ingin memutar ulang audio per segmen dari layar detail."
    override val privacyBackupSectionTitle = "Privasi & Cadangan Terenkripsi"
    override val biometricLockTitle = "Kunci aplikasi dengan biometrik"
    override val biometricLockSubtitle = "Minta sidik jari, wajah, atau PIN perangkat setiap kali Meetary dibuka."
    override val biometricUnavailableNote = "Kunci layar atau biometrik belum aktif di pengaturan Android perangkat ini."
    override val biometricPromptTitle = "Buka Meetary"
    override val biometricPromptSubtitle = "Verifikasi identitas untuk mengakses catatan rapat"
    override val unlockAppCta = "Buka Kunci"
    override val backupExportCta = "Ekspor Backup (.enc)"
    override val backupRestoreCta = "Pulihkan Backup"
    override val backupPassphraseExportTitle = "Sandi Enkripsi Backup"
    override val backupPassphraseRestoreTitle = "Masukkan Sandi Backup"
    override val backupPassphraseLabel = "Kata sandi (min. 6 karakter)"
    override val backupPassphraseHint = "Gunakan sandi yang mudah diingat saat pindah HP"
    override val backupPassphraseTooShort = "Minimal 6 karakter."
    override val backupExportSuccess: (count: Int) -> String = { count -> "Backup terenkripsi berhasil ($count rapat)." }
    override val backupRestoreSuccess: (count: Int) -> String = { count -> "Pemulihan selesai ($count rapat dipulihkan)." }

    override val navMeetings = "Rapat"
    override val navDocuments = "Dokumen"
    override val navProjects = "Proyek"
    override val uploadDocumentCta = "Unggah SOP / PDF"
    override val pasteTextShortCta = "Tempel Teks"
    override val importShortCta = "Impor"
    override val analyzingDocumentLabel = "Memecah dokumen & menyusun mind map..."
    override val emptyDocumentsTitle = "Belum ada breakdown dokumen"
    override val emptyDocumentsBody = "Unggah file SOP, alur bisnis (PDF, DOCX, TXT, MD), atau tempel teks untuk dipecah menjadi tahapan alur dan mind map brainstorming."
    override val documentNotFoundTitle = "Dokumen tidak ditemukan"
    override val documentNotFoundBody = "Dokumen breakdown ini mungkin sudah dihapus."
    override val documentAnalysisFailedTitle = "Gagal menganalisis dokumen"
    override val docStatusAnalyzing = "Menganalisis"
    override val mindMapBranchesCount: (count: Int) -> String = { c -> "$c cabang" }
    override val tabMindMap = "Mind Map"
    override val tabWorkflowSop = "Alur & SOP"
    override val tabBrainstorm = "Brainstorming"
    override val mindMapCanvasMode = "Kanvas Visual"
    override val mindMapOutlineMode = "Pohon Interaktif"
    override val mindMapCanvasHint = "Geser dengan satu jari untuk memindahkan kanvas, cubit atau pakai tombol +/- untuk zoom."
    override val mindMapZoomIn = "Perbesar mind map"
    override val mindMapZoomOut = "Perkecil mind map"
    override val mindMapResetView = "Atur ulang tampilan mind map"
    override val mindMapFullscreenCta = "Layar penuh"
    override val workflowDiagramMode = "Diagram Alur"
    override val workflowMermaidCodeMode = "Kode Mermaid"
    override val workflowListMode = "Daftar"
    override val copyMermaidCta = "Salin Mermaid"
    override val copiedMermaidSnackbar = "Kode Mermaid disalin ke clipboard."
    override val regenerateWorkflowCta = "Buat Ulang Diagram Per Role"
    override val workflowDiagramHint = "Setiap role dipisahkan per jalur agar alur mudah dibaca. Cubit untuk zoom atau tekan ikon layar penuh."
    override val addNodeShortCta = "Tambah Ide"
    override val addBrainstormNodeTitle = "Tambah cabang brainstorming"
    override val mindMapNodeLabel = "Judul cabang / ide"
    override val mindMapNodeNote = "Catatan singkat (opsional)"
    override val workflowStepsTitle = "Tahapan Alur & SOP"
    override val brainstormPromptsTitle = "Pertanyaan & Ide Brainstorming"
    override val brainstormPurposeLabel = "Maksud & Tujuan"
    override val brainstormEditAiCta = "Edit dengan AI"
    override val brainstormEditDialogTitle = "Tingkatkan Brainstorming dengan AI"
    override val brainstormEditDialogHelper = "Minta AI mempertajam pertanyaan, melengkapi maksud & tujuan, atau mengganti pertanyaan yang terlalu umum."
    override val brainstormEditPlaceholder = "Contoh: Ganti pertanyaan no. 2 jadi bahas risiko kegagalan offline, dan tambahkan fokus keamanan..."
    override val brainstormQuickImproveChip = "Pertajam & lengkapi tujuan"
    override val brainstormQuickRiskChip = "Fokuskan ke risiko & edge case"
    override val brainstormQuickReplaceChip = "Ganti pertanyaan yang umum"
    override val brainstormApplyingLabel = "AI sedang menyusun ulang..."
    override val addToMindMapCta = "Masukkan ke Mind Map"
    override val addedToMindMapSnackbar = "Ide ditambahkan ke Mind Map."
    override val pasteDocumentDialogTitle = "Tempel teks SOP / dokumen"
    override val documentTitleLabel = "Judul dokumen"
    override val documentTitleHint = "Contoh: SOP Onboarding Klien"
    override val documentBodyLabel = "Isi dokumen / alur bisnis"
    override val documentBodyHint = "Tempel isi SOP atau catatan proses di sini..."
    override val analyzeDocumentCta = "Buat Mind Map"
    override val deleteDocumentCta = "Hapus Dokumen"
    override val deleteDocumentDialogTitle = "Hapus breakdown dokumen?"
    override val deleteDocumentDialogBody = "Ringkasan SOP dan mind map untuk dokumen ini akan dihapus permanen."
    override val assignProjectCta = "Proyek"
    override val standaloneOption = "Mandiri (Tanpa Proyek)"
    override val createProjectCta = "Buat Proyek"
    override val createProjectTitle = "Proyek baru"
    override val editProjectTitle = "Ubah proyek"
    override val projectNameLabel = "Nama proyek"
    override val projectDescLabel = "Deskripsi singkat (opsional)"
    override val emptyProjectsTitle = "Belum ada proyek"
    override val emptyProjectsBody = "Buat proyek untuk menggabungkan rekaman rapat dan dokumen mind map dalam satu tempat, atau tetap rekam mandiri dari tab Rapat."
    override val projectNotFoundTitle = "Proyek tidak ditemukan"
    override val projectNotFoundBody = "Proyek ini mungkin sudah dihapus."
    override val deleteProjectDialogTitle = "Hapus proyek?"
    override val deleteProjectDialogBody = "Folder proyek dihapus, tetapi rekaman rapat dan dokumen di dalamnya tetap aman sebagai item mandiri."
    override val recordInProjectCta = "Rekam di Proyek Ini"
    override val projectMeetingsEmptyTitle = "Belum ada rekaman di proyek ini"
    override val projectMeetingsEmptyBody = "Mulai rekam rapat baru atau impor file audio langsung untuk proyek ini."
    override val projectMeetingsCount: (count: Int) -> String = { c -> "$c rapat" }
    override val projectDocumentsCount: (count: Int) -> String = { c -> "$c dokumen" }

    override val selectedCountLabel: (count: Int) -> String = { c -> "$c dipilih" }
    override val selectAllLabel = "Pilih semua"
    override val deselectAllLabel = "Batalkan semua pilihan"
    override val batchDeleteMeetingsTitle: (count: Int) -> String = { c -> "Hapus $c catatan rapat?" }
    override val batchDeleteMeetingsBody = "Ringkasan, tugas, foto dokumentasi, dan file audio untuk semua rapat terpilih akan dihapus permanen."
    override val batchDeleteDocumentsTitle: (count: Int) -> String = { c -> "Hapus $c dokumen SOP?" }
    override val batchDeleteDocumentsBody = "Semua breakdown dokumen dan mind map yang dipilih akan dihapus permanen."
    override val batchDeleteProjectsTitle: (count: Int) -> String = { c -> "Hapus $c proyek terpilih?" }
    override val batchDeleteProjectsBody = "Folder proyek terpilih dihapus, sementara rekaman rapat dan dokumen di dalamnya tetap aman sebagai item mandiri."
    override val batchDeletedSnackbar: (count: Int) -> String = { c -> "$c item berhasil dihapus." }

    override val meetingLocationLabel = "Lokasi / tempat rapat (opsional)"
    override val meetingLocationHint = "Contoh: Ruang Meeting Lt. 3 / Google Meet"
    override val editLocationCta = "Ubah Lokasi Rapat"

    override val aiEditButtonLabel = "Edit dengan AI"
    override val aiEditDialogTitle = "Edit MoM & Tugas dengan AI"
    override val aiEditDialogHelper = "Tulis permintaan revisi atau tambahan. AI akan memeriksa langsung transkrip lengkap rapat sebelum memperbarui ringkasan dan daftar tugas."
    override val aiEditInputPlaceholder = "Contoh: Di action items ada tugas Budi soal revisi UI yang terlewat, cek transkrip dan tambahkan..."
    override val aiEditQuickTasksChip = "Cek tugas terlewat di transkrip"
    override val aiEditQuickDetailsChip = "Lengkapi angka & spesifikasi"
    override val aiEditQuickDecisionsChip = "Perjelas keputusan utama"
    override val aiEditApplyCta = "Terapkan dengan AI"
    override val aiEditApplyingLabel = "AI sedang memeriksa transkrip..."

    override val photosSectionTitle = "Dokumentasi Foto"
    override val photosWatermarkHint = "Setiap foto otomatis diberi watermark judul rapat, tempat, waktu & durasi saat ditampilkan maupun diekspor ke PDF."
    override val addPhotoGalleryCta = "Galeri"
    override val addPhotoCameraCta = "Kamera"
    override val photosEmptyHint = "Tambahkan foto papan tulis, slide presentasi, atau dokumentasi rapat untuk disertakan di PDF."
    override val photoAddedSnackbar = "Foto dokumentasi ditambahkan."
    override val photoDeleteCta = "Hapus Foto"
    override val photoPreviewTitle = "Pratinjau Foto Watermark"

    override val openSourceFileCta = "Buka Dokumen"
    override val noAppToOpenFileError = "Tidak ada aplikasi di perangkat untuk membuka jenis file ini."
    override val importTemplateSheetTitle = "Pilih Template Ringkasan"
    override val importTemplateSheetSubtitle = "Tentukan format MoM terlebih dahulu sebelum memilih file audio atau rekaman layar."
    override val importTemplateContinueCta = "Pilih File Audio / Video"
    override val templateDescription: (MeetingTemplate) -> String = { t ->
        when (t) {
            MeetingTemplate.GENERAL -> "Agenda, pembahasan per topik, keputusan & daftar tugas"
            MeetingTemplate.STANDUP -> "Progres selesai, sedang dikerjakan & hambatan tim"
            MeetingTemplate.INTERVIEW -> "Latar belakang kandidat, kelebihan, catatan & tindak lanjut"
            MeetingTemplate.CLIENT -> "Kebutuhan klien, kesepakatan ruang lingkup, deliverable & risiko"
            MeetingTemplate.LECTURE -> "Intisari materi, konsep utama, kesimpulan & pertanyaan lanjutan"
        }
    }
    override val compactRecordShortCta = "Rekam"
    override val compactUploadShortCta = "Unggah"
    override val searchDocumentsPlaceholder = "Cari judul dokumen, file, atau ringkasan"

    override val removeFromMindMapCta = "Hapus dari Mind Map"
    override val removedFromMindMapSnackbar = "Ide dihapus dari Mind Map."
    override val deleteMindMapNodeCta = "Hapus"
    override val deleteMindMapBranchTitle = "Hapus cabang Mind Map?"
    override val deleteMindMapBranchBody: (childCount: Int) -> String = { c ->
        "Cabang ini beserta $c sub-cabang di bawahnya akan dihapus dari Mind Map."
    }
    override val deletedMindMapNodeSnackbar = "Cabang dihapus dari Mind Map."
    override val deleteBrainstormItemCta = "Hapus pertanyaan"
    override val deletedBrainstormItemSnackbar = "Pertanyaan brainstorming dihapus."
}

@Immutable
object EnglishStrings : AppStrings {
    override val appName = "Meetary"
    override val homeTitle = "Meetary"
    override val homeSubtitle = "Structured meeting minutes from chunked audio"
    override val searchPlaceholder = "Search title, overview, decisions, or tag"
    override val clearSearch = "Clear search"
    override val startRecordingCta = "Start Recording"
    override val importAudioCta = "Import audio file"
    override val importingAudioLabel = "Splitting and importing audio..."
    override val openTasksLabel = "Open tasks"
    override val allProjectsChip = "All"
    override val resumeRecordingBanner = "Recording in progress"
    override val openActiveSession = "Open Session"
    override val apiKeyMissingTitle = "Google AI Studio API key not set"
    override val apiKeyMissingBody = "Add your API key in Settings so recorded audio chunks can be sent to Gemini and summarized."
    override val configureApiKeyCta = "Set API Key"
    override val emptyMeetingsTitle = "No meeting notes yet"
    override val emptyMeetingsBody = "Record from your microphone or import an audio file. Audio splits automatically every few minutes, processes in the background, and merges into an overview, key decisions, and action items."
    override val emptySearchTitle = "No matching meetings"
    override val emptySearchBody = "Try another keyword or clear the active project filter."
    override val loadingArchive = "Loading meeting archive..."
    override val settingsLabel = "Settings"
    override val toggleThemeLabel = "Toggle light or dark theme"
    override val statusRecording = "Recording"
    override val statusFinalizing = "Summarizing"
    override val statusCompleted = "Completed"
    override val statusAttention = "Needs attention"
    override val chunksCountLabel: (done: Int, total: Int) -> String = { done, total -> "$done/$total chunks" }
    override val actionsCountLabel: (done: Int, total: Int) -> String = { done, total -> "$done/$total tasks" }

    override val openTasksTitle = "Open Action Items"
    override val openTasksEmptyTitle = "All tasks completed"
    override val openTasksEmptyBody = "Unchecked action items from every meeting are collected here."
    override val addToCalendarCta = "Calendar"
    override val setReminderCta = "Remind"
    override val clearReminderCta = "Clear Reminder"
    override val reminderDialogTitle = "Schedule task reminder"
    override val reminderIn1Hour = "In 1 hour"
    override val reminderIn3Hours = "In 3 hours"
    override val reminderTomorrowMorning = "Tomorrow at 09:00"
    override val reminderScheduledSnackbar = "Task reminder scheduled."
    override val reminderClearedSnackbar = "Task reminder canceled."

    override val recordScreenTitle = "Recording Session"
    override val meetingTitleLabel = "Meeting title (optional)"
    override val meetingTitleHint = "Example: Q3 Product Sync"
    override val projectTagLabel = "Project tag (optional)"
    override val projectTagHint = "Example: Mobile App, Client A"
    override val templateLabel = "Summary template"
    override val templateName: (MeetingTemplate) -> String = { t ->
        when (t) {
            MeetingTemplate.GENERAL -> "General Meeting"
            MeetingTemplate.STANDUP -> "Daily Standup"
            MeetingTemplate.INTERVIEW -> "Interview"
            MeetingTemplate.CLIENT -> "Client Call"
            MeetingTemplate.LECTURE -> "Lecture / Talk"
        }
    }
    override val micPermissionTitle = "Microphone permission required"
    override val micPermissionBody = "Meetary needs microphone access to record your meeting and split audio into short segments."
    override val grantMicPermissionCta = "Allow Microphone"
    override val readyToRecordHint: (chunkMinutes: Int) -> String = { min -> "Audio automatically rotates every $min minutes and uploads to Gemini in the background." }
    override val beginCaptureCta = "Start Capture"
    override val pauseCta = "Pause"
    override val resumeCta = "Resume"
    override val sendChunkNowCta = "Send Chunk"
    override val stopAndSummarizeCta = "Stop & Summarize"
    override val markMomentCta = "Mark Moment"
    override val bookmarkDialogTitle = "Mark key moment"
    override val bookmarkNoteHint = "Short note (optional, e.g. Pricing decision)"
    override val bookmarksTitle = "Marked Moments"
    override val activeChunkProgress: (index: Int, elapsed: String, target: String) -> String = { idx, elapsed, target -> "Chunk #$idx  $elapsed / $target" }
    override val liveChunkFeedTitle = "Audio Chunk Queue"
    override val liveChunkFeedEmpty = "The first audio segment is recording and will appear here once queued for Gemini."
    override val recordingPausedState = "Paused"
    override val recordingActiveState = "Recording live"
    override val apiKeyWarningDuringRecord = "API key is missing. Audio will still record locally and can be retried after saving your key."

    override val detailBackLabel = "Back"
    override val detailLoading = "Opening meeting notes..."
    override val detailNotFoundTitle = "Meeting not found"
    override val detailNotFoundBody = "This meeting may have been deleted from the device."
    override val returnHomeCta = "Return to List"
    override val moreActionsLabel = "More actions"
    override val tabSummary = "Summary"
    override val tabTranscript = "Transcript"
    override val tabAsk = "Ask Meeting"
    override val tabSegments = "Chunks"
    override val overviewSectionTitle = "Overview"
    override val momParticipantsTitle = "Participants"
    override val momAgendaTitle = "Agenda"
    override val momDiscussionTitle = "Discussion Points"
    override val momOutcomeLabel = "Outcome:"
    override val momOpenIssuesTitle = "Open Issues / Parking Lot"
    override val editParticipantsCta = "Edit MoM Participants"
    override val editParticipantsHelper = "Separate participant names by line or comma."
    override val editAgendaCta = "Edit MoM Agenda"
    override val editAgendaHelper = "Enter one agenda item per line."
    override val editOpenIssuesCta = "Edit Open Issues"
    override val editOpenIssuesHelper = "Enter one open issue or parking lot item per line."
    override val decisionsSectionTitle = "Key Decisions"
    override val actionItemsSectionTitle = "Action Items"
    override val chunksSectionTitle = "Audio Chunks"
    override val finalizingBannerTitle = "Building final summary"
    override val finalizingBannerBody = "Remaining audio segments are being processed and merged into structured minutes."
    override val attentionBannerTitle = "Some segments failed to process"
    override val retryAllCta = "Retry Failed"
    override val regenerateSummaryCta = "Regenerate Summary"
    override val noDecisionsText = "No explicit decisions were captured in this meeting."
    override val noActionItemsText = "No action items were captured in this meeting."
    override val copySummaryCta = "Copy"
    override val shareSummaryCta = "Share"
    override val exportMarkdownCta = "Export Markdown (.md)"
    override val exportPdfCta = "Save Editorial PDF"
    override val sharePdfCta = "Share / Open PDF"
    override val exportedSnackbar = "File exported."
    override val renameMeetingCta = "Rename"
    override val editProjectTagCta = "Edit Project Tag"
    override val changeTemplateCta = "Change Template & Regenerate"
    override val deleteMeetingCta = "Delete Meeting"
    override val editOverviewCta = "Edit"
    override val editDecisionsCta = "Edit"
    override val editDecisionsHelper = "Enter one decision per line."
    override val addActionItemCta = "Add Task"
    override val actionDescLabel = "Task description"
    override val actionOwnerLabel = "Owner (optional)"
    override val actionDueLabel = "Due hint (optional)"
    override val deleteItemLabel = "Delete task"
    override val copiedSnackbar = "Summary copied to clipboard."
    override val deleteDialogTitle = "Delete meeting notes?"
    override val deleteDialogBody = "The summary, checklist, Q&A history, and any remaining audio chunk files for this meeting will be permanently removed."
    override val cancelLabel = "Cancel"
    override val confirmDeleteLabel = "Delete"
    override val saveLabel = "Save"
    override val renameDialogTitle = "Rename meeting"
    override val chunkStatusQueued = "Queued"
    override val chunkStatusProcessing = "Processing"
    override val chunkStatusDone = "Done"
    override val chunkStatusFailed = "Failed"
    override val chunkStatusSkippedSilent = "Silent (skipped)"
    override val retryChunkCta = "Retry"
    override val processSilentChunkCta = "Process Anyway"
    override val playChunkLabel = "Play chunk audio"
    override val pauseChunkLabel = "Pause chunk audio"
    override val segmentLabel: (index: Int, offset: String) -> String = { idx, offset -> "Chunk #$idx ($offset)" }
    override val tokensUsedLabel: (total: Int) -> String = { total -> "$total tokens" }

    override val transcriptSearchPlaceholder = "Search inside transcript"
    override val transcriptEmptyTitle = "No transcript yet"
    override val transcriptEmptyBody = "Segment transcripts appear here once audio chunks finish processing."
    override val askPlaceholder = "Ask a question about this meeting..."
    override val askSendCta = "Ask"
    override val askEmptyTitle = "Ask about this meeting"
    override val askEmptyBody = "Ask specific questions about decisions, reasoning, or details discussed in the recorded segments."
    override val askThinkingLabel = "Searching meeting notes for an answer..."

    override val settingsTitle = "Settings"
    override val apiSectionTitle = "Google AI Studio API Key"
    override val apiSectionHelper = "Your key is encrypted locally with Android Keystore and sent directly from this device to Gemini."
    override val apiKeyFieldLabel = "API Key"
    override val apiKeyFieldHint = "Paste AIza... key"
    override val apiKeySavedStatus: (masked: String) -> String = { masked -> "Encrypted key saved: $masked" }
    override val apiKeyNotSetStatus = "No API key saved yet"
    override val saveApiKeyCta = "Save Key"
    override val clearApiKeyCta = "Remove Key"
    override val testConnectionCta = "Test Connection"
    override val testingConnectionLabel = "Testing connection..."
    override val connectionSuccessLabel: (model: String) -> String = { model -> "Connected to $model" }
    override val connectionFailedLabel: (reason: String) -> String = { reason -> "Connection failed: $reason" }
    override val apiKeySavedSnackbar = "API key encrypted and saved."
    override val apiKeyClearedSnackbar = "API key removed from device."
    override val showKeyLabel = "Show API key"
    override val hideKeyLabel = "Hide API key"

    override val modelSectionTitle = "Gemini Model & Rate Limits"
    override val modelDropdownLabel = "Select active model"
    override val syncModelsCta = "Sync Models from AI Studio"
    override val syncingModelsLabel = "Fetching model list..."
    override val modelsSyncedStatus: (count: Int) -> String = { count -> "$count active models loaded from your AI Studio account." }
    override val rateLimitUsageLabel: (todayCount: Int, rpdLimit: Int?, minuteCount: Int, rpmLimit: Int?) -> String = { today, rpd, minute, rpm ->
        val rpdText = if (rpd != null) "$today/$rpd RPD" else "$today req today"
        val rpmText = if (rpm != null) "$minute/$rpm RPM" else "$minute req/min"
        "Realtime local: $rpdText  |  $rpmText"
    }
    override val rateLimitTokenUsageLabel: (minuteTokens: Long, tpmLabel: String, todayTokens: Long) -> String = { minTok, tpmLabel, todayTok ->
        "Tokens: $minTok / $tpmLabel (this min)  |  $todayTok tokens today"
    }
    override val rateLimitDisclaimer = "Reference Free Tier limits per project. Exact live caps follow your Google AI Studio dashboard."
    override val customModelLabel = "Or enter a custom model ID"
    override val applyModelCta = "Apply Model"
    override val defaultTemplateSectionTitle = "Default Summary Template"
    override val chunkSectionTitle = "Audio Chunk Interval"
    override val chunkSectionHelper = "Shorter chunks upload faster and recover more easily on unstable connections."
    override val minutesUnit: (min: Int) -> String = { min -> if (min == 1) "1 minute" else "$min minutes" }
    override val skipSilentTitle = "Skip silent chunks automatically"
    override val skipSilentSubtitle = "Save token quota by skipping segments with no detected speech."
    override val glossarySectionTitle = "Glossary & Participant Names"
    override val glossaryHelper = "List team names, projects, or acronyms (comma or line separated) to improve transcription spelling."
    override val glossaryHint = "Example: Meetary, ATOL, Budi Santoso, API v2"
    override val saveGlossaryCta = "Save Glossary"
    override val glossarySavedSnackbar = "Glossary saved."
    override val basePromptSectionTitle = "Base Summary Prompt (Cross-Model)"
    override val basePromptHelper = "Sent as system_instruction to every Gemini model (Flash-Lite, Flash, Pro) so point coverage, concrete numbers, specs, and MoM depth stay consistent."
    override val saveBasePromptCta = "Save Base Prompt"
    override val resetBasePromptCta = "Reset Default"
    override val basePromptSavedSnackbar = "Base prompt saved."
    override val basePromptResetSnackbar = "Base prompt reset to default."
    override val tokenUsageSectionTitle = "Gemini Token Usage"
    override val tokenUsageMonthLabel = "This month"
    override val tokenUsageAllTimeLabel = "All recorded"
    override val tokenUsageSummary: (total: Long, prompt: Long, output: Long, calls: Int) -> String = { total, prompt, output, calls -> "$total tokens ($prompt in, $output out, $calls requests)" }
    override val tokenUsageEmpty = "No Gemini token usage recorded yet."
    override val languageSectionTitle = "Language"
    override val uiLanguageLabel = "Interface language"
    override val summaryLanguageLabel = "Summary output language"
    override val summaryLangFollowUi = "Follow UI language"
    override val summaryLangIndonesian = "Indonesian"
    override val summaryLangEnglish = "English"
    override val summaryLangAuto = "Match spoken language"
    override val appearanceSectionTitle = "Appearance"
    override val themeSystem = "System"
    override val themeLight = "Light"
    override val themeDark = "Dark"
    override val storageSectionTitle = "Audio Storage"
    override val keepAudioTitle = "Keep audio files after summary finishes"
    override val keepAudioSubtitle = "Enable if you want to play back individual audio segments in meeting detail."
    override val privacyBackupSectionTitle = "Privacy & Encrypted Backup"
    override val biometricLockTitle = "Biometric app lock"
    override val biometricLockSubtitle = "Require fingerprint, face, or device PIN whenever opening Meetary."
    override val biometricUnavailableNote = "Device lock or biometrics are not configured in Android Settings."
    override val biometricPromptTitle = "Unlock Meetary"
    override val biometricPromptSubtitle = "Verify your identity to access meeting notes"
    override val unlockAppCta = "Unlock"
    override val backupExportCta = "Export Backup (.enc)"
    override val backupRestoreCta = "Restore Backup"
    override val backupPassphraseExportTitle = "Backup Encryption Passphrase"
    override val backupPassphraseRestoreTitle = "Enter Backup Passphrase"
    override val backupPassphraseLabel = "Passphrase (min. 6 characters)"
    override val backupPassphraseHint = "Remember this passphrase for restoring on another phone"
    override val backupPassphraseTooShort = "At least 6 characters required."
    override val backupExportSuccess: (count: Int) -> String = { count -> "Encrypted backup saved ($count meetings)." }
    override val backupRestoreSuccess: (count: Int) -> String = { count -> "Restore finished ($count meetings restored)." }

    override val navMeetings = "Meetings"
    override val navDocuments = "Documents"
    override val navProjects = "Projects"
    override val uploadDocumentCta = "Upload SOP / PDF"
    override val pasteTextShortCta = "Paste Text"
    override val importShortCta = "Import"
    override val analyzingDocumentLabel = "Breaking down document & building mind map..."
    override val emptyDocumentsTitle = "No document breakdowns yet"
    override val emptyDocumentsBody = "Upload an SOP or business flow (PDF, DOCX, TXT, MD), or paste text to break it into workflow steps and an interactive brainstorming mind map."
    override val documentNotFoundTitle = "Document not found"
    override val documentNotFoundBody = "This document breakdown may have been deleted."
    override val documentAnalysisFailedTitle = "Document analysis failed"
    override val docStatusAnalyzing = "Analyzing"
    override val mindMapBranchesCount: (count: Int) -> String = { c -> "$c branches" }
    override val tabMindMap = "Mind Map"
    override val tabWorkflowSop = "Workflow & SOP"
    override val tabBrainstorm = "Brainstorming"
    override val mindMapCanvasMode = "Visual Canvas"
    override val mindMapOutlineMode = "Interactive Tree"
    override val mindMapCanvasHint = "Drag to pan, pinch or use the +/- buttons to zoom the mind map."
    override val mindMapZoomIn = "Zoom in mind map"
    override val mindMapZoomOut = "Zoom out mind map"
    override val mindMapResetView = "Reset mind map view"
    override val mindMapFullscreenCta = "Fullscreen"
    override val workflowDiagramMode = "Flow Diagram"
    override val workflowMermaidCodeMode = "Mermaid Code"
    override val workflowListMode = "Steps"
    override val copyMermaidCta = "Copy Mermaid"
    override val copiedMermaidSnackbar = "Mermaid code copied to clipboard."
    override val regenerateWorkflowCta = "Regenerate Per-Role Diagram"
    override val workflowDiagramHint = "Each role is grouped in its own lane for clarity. Pinch to zoom or tap fullscreen."
    override val addNodeShortCta = "Add Idea"
    override val addBrainstormNodeTitle = "Add brainstorming node"
    override val mindMapNodeLabel = "Branch or idea title"
    override val mindMapNodeNote = "Short note (optional)"
    override val workflowStepsTitle = "Workflow & SOP Steps"
    override val brainstormPromptsTitle = "Brainstorming Questions & Ideas"
    override val brainstormPurposeLabel = "Why This Matters"
    override val brainstormEditAiCta = "Edit with AI"
    override val brainstormEditDialogTitle = "Refine Brainstorming with AI"
    override val brainstormEditDialogHelper = "Ask AI to sharpen questions, enrich their purpose, or replace generic prompts with targeted ones."
    override val brainstormEditPlaceholder = "Example: Replace #2 with offline failure scenarios and add security questions..."
    override val brainstormQuickImproveChip = "Sharpen & enrich purpose"
    override val brainstormQuickRiskChip = "Focus on risks & edge cases"
    override val brainstormQuickReplaceChip = "Replace generic questions"
    override val brainstormApplyingLabel = "AI is refining..."
    override val addToMindMapCta = "Add to Mind Map"
    override val addedToMindMapSnackbar = "Idea added to Mind Map."
    override val pasteDocumentDialogTitle = "Paste SOP / document text"
    override val documentTitleLabel = "Document title"
    override val documentTitleHint = "Example: Client Onboarding SOP"
    override val documentBodyLabel = "Document or workflow content"
    override val documentBodyHint = "Paste your SOP or process notes here..."
    override val analyzeDocumentCta = "Build Mind Map"
    override val deleteDocumentCta = "Delete Document"
    override val deleteDocumentDialogTitle = "Delete document breakdown?"
    override val deleteDocumentDialogBody = "The SOP breakdown and mind map for this document will be permanently removed."
    override val assignProjectCta = "Project"
    override val standaloneOption = "Standalone (No Project)"
    override val createProjectCta = "New Project"
    override val createProjectTitle = "New project"
    override val editProjectTitle = "Edit project"
    override val projectNameLabel = "Project name"
    override val projectDescLabel = "Short description (optional)"
    override val emptyProjectsTitle = "No projects yet"
    override val emptyProjectsBody = "Create a project to group recordings and document mind maps together, or keep recording standalone from the Meetings tab."
    override val projectNotFoundTitle = "Project not found"
    override val projectNotFoundBody = "This project may have been deleted."
    override val deleteProjectDialogTitle = "Delete project?"
    override val deleteProjectDialogBody = "The project folder is removed, while its recordings and documents remain safe as standalone items."
    override val recordInProjectCta = "Record in Project"
    override val projectMeetingsEmptyTitle = "No recordings in this project"
    override val projectMeetingsEmptyBody = "Start a new recording or import audio directly into this project."
    override val projectMeetingsCount: (count: Int) -> String = { c -> if (c == 1) "1 meeting" else "$c meetings" }
    override val projectDocumentsCount: (count: Int) -> String = { c -> if (c == 1) "1 document" else "$c documents" }

    override val selectedCountLabel: (count: Int) -> String = { c -> "$c selected" }
    override val selectAllLabel = "Select all"
    override val deselectAllLabel = "Clear selection"
    override val batchDeleteMeetingsTitle: (count: Int) -> String = { c -> "Delete $c meetings?" }
    override val batchDeleteMeetingsBody = "Summaries, action items, documentation photos, and audio files for the selected meetings will be permanently removed."
    override val batchDeleteDocumentsTitle: (count: Int) -> String = { c -> "Delete $c SOP documents?" }
    override val batchDeleteDocumentsBody = "All selected document breakdowns and mind maps will be permanently removed."
    override val batchDeleteProjectsTitle: (count: Int) -> String = { c -> "Delete $c selected projects?" }
    override val batchDeleteProjectsBody = "Selected project folders will be removed while their meetings and documents remain safe as standalone items."
    override val batchDeletedSnackbar: (count: Int) -> String = { c -> "$c items deleted." }

    override val meetingLocationLabel = "Meeting location / venue (optional)"
    override val meetingLocationHint = "Example: Meeting Room 3F / Google Meet"
    override val editLocationCta = "Edit Meeting Location"

    override val aiEditButtonLabel = "Edit with AI"
    override val aiEditDialogTitle = "Edit MoM & Tasks with AI"
    override val aiEditDialogHelper = "Describe what to add or revise. AI checks the full meeting transcript directly before updating the summary and action items."
    override val aiEditInputPlaceholder = "Example: Add Budi's UI revision task that was missed in action items by checking the transcript..."
    override val aiEditQuickTasksChip = "Check missed tasks in transcript"
    override val aiEditQuickDetailsChip = "Add missing numbers & specs"
    override val aiEditQuickDecisionsChip = "Clarify key decisions"
    override val aiEditApplyCta = "Apply with AI"
    override val aiEditApplyingLabel = "AI is checking the transcript..."

    override val photosSectionTitle = "Meeting Photos"
    override val photosWatermarkHint = "Every photo automatically includes a watermark with the meeting title, location, date & duration in preview and PDF export."
    override val addPhotoGalleryCta = "Gallery"
    override val addPhotoCameraCta = "Camera"
    override val photosEmptyHint = "Attach whiteboard shots, slides, or meeting photos to include them in your exported PDF."
    override val photoAddedSnackbar = "Photo added to meeting."
    override val photoDeleteCta = "Delete Photo"
    override val photoPreviewTitle = "Watermarked Photo Preview"

    override val openSourceFileCta = "Open File"
    override val noAppToOpenFileError = "No app found on this device to open this file type."
    override val importTemplateSheetTitle = "Choose Summary Template"
    override val importTemplateSheetSubtitle = "Pick your MoM structure first before choosing an audio or screen-recording file."
    override val importTemplateContinueCta = "Choose Audio / Video File"
    override val templateDescription: (MeetingTemplate) -> String = { t ->
        when (t) {
            MeetingTemplate.GENERAL -> "Agenda, structured discussion points, decisions & action items"
            MeetingTemplate.STANDUP -> "Completed updates, work in progress & blockers"
            MeetingTemplate.INTERVIEW -> "Candidate background, strengths, concerns & next steps"
            MeetingTemplate.CLIENT -> "Client requirements, commercial scope, deliverables & risks"
            MeetingTemplate.LECTURE -> "Main thesis, core concepts, conclusions & follow-ups"
        }
    }
    override val compactRecordShortCta = "Record"
    override val compactUploadShortCta = "Upload"
    override val searchDocumentsPlaceholder = "Search document title, filename, or summary"

    override val removeFromMindMapCta = "Remove from Mind Map"
    override val removedFromMindMapSnackbar = "Idea removed from Mind Map."
    override val deleteMindMapNodeCta = "Delete"
    override val deleteMindMapBranchTitle = "Delete Mind Map branch?"
    override val deleteMindMapBranchBody: (childCount: Int) -> String = { c ->
        if (c == 1) "This node and 1 sub-node under it will be removed from the Mind Map."
        else "This node and $c sub-nodes under it will be removed from the Mind Map."
    }
    override val deletedMindMapNodeSnackbar = "Node removed from Mind Map."
    override val deleteBrainstormItemCta = "Delete question"
    override val deletedBrainstormItemSnackbar = "Brainstorming question removed."
}

fun stringsFor(language: AppLanguage): AppStrings =
    if (language == AppLanguage.EN) EnglishStrings else IndonesianStrings

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { IndonesianStrings }
