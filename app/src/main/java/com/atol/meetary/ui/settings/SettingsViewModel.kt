package com.atol.meetary.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.atol.meetary.AppContainer
import com.atol.meetary.data.local.AppLanguage
import com.atol.meetary.data.local.MeetingTemplate
import com.atol.meetary.data.local.SummaryLanguage
import com.atol.meetary.data.local.ThemePreference
import com.atol.meetary.data.local.TokenUsageAggregate
import com.atol.meetary.data.local.UserSettings
import com.atol.meetary.data.remote.ConnectionCheckResult
import com.atol.meetary.data.remote.GeminiModelCatalog
import com.atol.meetary.data.remote.GeminiModelOption
import com.atol.meetary.data.repository.ModelLiveUsage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val hasApiKey: Boolean = false,
    val maskedApiKey: String = "",
    val isTestingConnection: Boolean = false,
    val connectionResult: ConnectionCheckResult? = null,
    val availableModels: List<GeminiModelOption> = GeminiModelCatalog.curatedModels,
    val isSyncingModels: Boolean = false,
    val syncedModelsCount: Int? = null,
    val modelSyncError: String? = null,
    val todayModelRequests: Int = 0,
    val minuteModelRequests: Int = 0,
    val todayModelTokens: Long = 0L,
    val minuteModelTokens: Long = 0L,
    val todayRequestsByModel: Map<String, Int> = emptyMap(),
    val monthlyTokenUsage: TokenUsageAggregate = TokenUsageAggregate(0, 0, 0, 0),
    val allTimeTokenUsage: TokenUsageAggregate = TokenUsageAggregate(0, 0, 0, 0)
)

sealed interface SettingsEvent {
    data class BackupExported(val count: Int) : SettingsEvent
    data class BackupRestored(val count: Int) : SettingsEvent
    data class Error(val message: String) : SettingsEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val isTesting = MutableStateFlow(false)
    private val connectionResult = MutableStateFlow<ConnectionCheckResult?>(null)
    private val maskedPreview = MutableStateFlow(container.apiKeyVault.getMaskedPreview())
    private val availableModels = MutableStateFlow(GeminiModelCatalog.curatedModels)
    private val isSyncingModels = MutableStateFlow(false)
    private val syncedModelsCount = MutableStateFlow<Int?>(null)
    private val modelSyncError = MutableStateFlow<String?>(null)
    private val eventsChannel = Channel<SettingsEvent>(Channel.BUFFERED)
    val events = eventsChannel.receiveAsFlow()

    private val keyFlow = combine(
        container.apiKeyVault.hasApiKey,
        maskedPreview,
        isTesting,
        connectionResult
    ) { hasKey, masked, testing, testResult ->
        KeyMeta(hasKey, masked, testing, testResult)
    }

    private val modelSyncFlow = combine(
        availableModels,
        isSyncingModels,
        syncedModelsCount,
        modelSyncError
    ) { models, syncing, count, err ->
        ModelSyncMeta(models, syncing, count, err)
    }

    private val rateUsageFlow = container.settingsStore.settingsFlow.flatMapLatest { settings ->
        combine(
            container.repository.observeLiveUsageForModel(settings.modelId),
            container.repository.observeTodayRequestCountsByModel()
        ) { live, byModel -> live to byModel }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        container.settingsStore.settingsFlow,
        keyFlow,
        modelSyncFlow,
        rateUsageFlow,
        combine(
            container.repository.observeMonthlyTokenUsage(),
            container.repository.observeAllTimeTokenUsage()
        ) { m, a -> m to a }
    ) { settings, keyMeta, modelMeta, (liveUsage, todayByModel), (monthly, allTime) ->
        SettingsUiState(
            settings = settings,
            hasApiKey = keyMeta.hasKey,
            maskedApiKey = keyMeta.masked,
            isTestingConnection = keyMeta.testing,
            connectionResult = keyMeta.testResult,
            availableModels = modelMeta.models,
            isSyncingModels = modelMeta.syncing,
            syncedModelsCount = modelMeta.syncedCount,
            modelSyncError = modelMeta.error,
            todayModelRequests = liveUsage.requestsToday,
            minuteModelRequests = liveUsage.requestsLastMinute,
            todayModelTokens = liveUsage.tokensToday,
            minuteModelTokens = liveUsage.tokensLastMinute,
            todayRequestsByModel = todayByModel,
            monthlyTokenUsage = monthly,
            allTimeTokenUsage = allTime
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            hasApiKey = container.apiKeyVault.hasApiKey.value,
            maskedApiKey = container.apiKeyVault.getMaskedPreview()
        )
    )

    fun saveApiKey(rawKey: String) {
        container.apiKeyVault.saveApiKey(rawKey)
        maskedPreview.value = container.apiKeyVault.getMaskedPreview()
        connectionResult.value = null
        syncModelsFromAiStudio()
    }

    fun clearApiKey() {
        container.apiKeyVault.clearApiKey()
        maskedPreview.value = ""
        connectionResult.value = null
        availableModels.value = GeminiModelCatalog.curatedModels
        syncedModelsCount.value = null
        modelSyncError.value = null
    }

    fun testConnection(pendingInputKey: String, modelId: String) {
        viewModelScope.launch {
            isTesting.value = true
            connectionResult.value = null
            val keyToTest = pendingInputKey.trim().ifEmpty { container.apiKeyVault.getApiKey() }
            val result = container.repository.testApiConnection(keyToTest, modelId)
            connectionResult.value = result
            isTesting.value = false
            if (result.success) {
                syncModelsFromAiStudio(keyToTest)
            }
        }
    }

    fun syncModelsFromAiStudio(apiKeyOverride: String = "") {
        if (isSyncingModels.value) return
        viewModelScope.launch {
            isSyncingModels.value = true
            modelSyncError.value = null
            container.repository.fetchAvailableModels(apiKeyOverride)
                .onSuccess { liveList ->
                    availableModels.value = GeminiModelCatalog.mergeWithLiveModels(liveList)
                    syncedModelsCount.value = liveList.size
                }
                .onFailure { err ->
                    modelSyncError.value = err.localizedMessage ?: "Failed to load models"
                }
            isSyncingModels.value = false
        }
    }

    fun setModelId(modelId: String) {
        viewModelScope.launch {
            container.settingsStore.setModelId(modelId)
            connectionResult.value = null
        }
    }

    fun setDefaultTemplate(template: MeetingTemplate) {
        viewModelScope.launch {
            container.settingsStore.setDefaultTemplate(template)
        }
    }

    fun setChunkDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            container.settingsStore.setChunkDurationMinutes(minutes)
        }
    }

    fun setSkipSilentChunks(skip: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setSkipSilentChunks(skip)
        }
    }

    fun setGlossaryTerms(terms: String) {
        viewModelScope.launch {
            container.settingsStore.setGlossaryTerms(terms)
        }
    }

    fun setCustomBasePrompt(prompt: String) {
        viewModelScope.launch {
            container.settingsStore.setCustomBasePrompt(prompt)
        }
    }

    fun resetBasePrompt() {
        viewModelScope.launch {
            container.settingsStore.setCustomBasePrompt("")
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            container.settingsStore.setAppLanguage(language)
        }
    }

    fun setSummaryLanguage(language: SummaryLanguage) {
        viewModelScope.launch {
            container.settingsStore.setSummaryLanguage(language)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            container.settingsStore.setThemePreference(theme)
        }
    }

    fun setKeepAudioFiles(keep: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setKeepAudioFiles(keep)
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setBiometricLockEnabled(enabled)
        }
    }

    fun exportBackup(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            runCatching { container.repository.exportEncryptedBackup(uri, passphrase) }
                .onSuccess { count -> eventsChannel.send(SettingsEvent.BackupExported(count)) }
                .onFailure { err ->
                    eventsChannel.send(SettingsEvent.Error(err.localizedMessage ?: "Backup export failed"))
                }
        }
    }

    fun restoreBackup(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            runCatching { container.repository.restoreEncryptedBackup(uri, passphrase) }
                .onSuccess { count -> eventsChannel.send(SettingsEvent.BackupRestored(count)) }
                .onFailure { err ->
                    eventsChannel.send(SettingsEvent.Error(err.localizedMessage ?: "Restore failed (check passphrase)"))
                }
        }
    }

    private data class KeyMeta(
        val hasKey: Boolean,
        val masked: String,
        val testing: Boolean,
        val testResult: ConnectionCheckResult?
    )

    private data class ModelSyncMeta(
        val models: List<GeminiModelOption>,
        val syncing: Boolean,
        val syncedCount: Int?,
        val error: String?
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
