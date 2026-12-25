package com.atol.meetary

import android.app.Application
import com.atol.meetary.data.documents.DocumentReader
import com.atol.meetary.data.local.ApiKeyVault
import com.atol.meetary.data.local.MeetaryDatabase
import com.atol.meetary.data.local.SettingsStore
import com.atol.meetary.data.remote.GeminiApiClient
import com.atol.meetary.data.repository.MeetingRepository
import com.atol.meetary.data.repository.SharedImportController
import com.atol.meetary.recording.AudioImportChunker
import com.atol.meetary.recording.ChunkAudioPlayer
import com.atol.meetary.recording.RecordingController
import com.atol.meetary.security.CrashReporter
import com.atol.meetary.worker.ProcessingNotificationCenter

class AppContainer(application: Application) {
    val database: MeetaryDatabase = MeetaryDatabase.getInstance(application)
    val apiKeyVault: ApiKeyVault = ApiKeyVault(application)
    val settingsStore: SettingsStore = SettingsStore(application)
    val geminiApiClient: GeminiApiClient = GeminiApiClient()
    val audioImportChunker: AudioImportChunker = AudioImportChunker(application)
    val documentReader: DocumentReader = DocumentReader(application)
    val processingCenter: ProcessingNotificationCenter = ProcessingNotificationCenter(application)
    val chunkAudioPlayer: ChunkAudioPlayer = ChunkAudioPlayer()
    val repository: MeetingRepository = MeetingRepository(
        context = application,
        dao = database.meetingDao(),
        apiKeyVault = apiKeyVault,
        settingsStore = settingsStore,
        geminiApiClient = geminiApiClient,
        audioImportChunker = audioImportChunker,
        documentReader = documentReader,
        processingCenter = processingCenter
    )
    val recordingController: RecordingController = RecordingController(application)
    val sharedImportController: SharedImportController = SharedImportController(repository)
}

class MeetaryApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
        container = AppContainer(this)
    }
}
