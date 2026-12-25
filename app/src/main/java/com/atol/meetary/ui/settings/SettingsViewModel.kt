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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val hasApiKey: Boolean = false,
    val maskedApiKey: String = "",
    val isTestingConnection: Boolean = false,
    val connectionResult: ConnectionCheckResult? = null,
    val monthlyTokenUsage: TokenUsageAggregate = TokenUsageAggregate(0, 0, 0, 0),
    val allTimeTokenUsage: TokenUsageAggregate = TokenUsageAggregate(0, 0, 0, 0)
)

sealed interface SettingsEvent {
    data class BackupExported(val count: Int) : SettingsEvent
    data class BackupRestored(val count: Int) : SettingsEvent
    data class Error(val message: String) : SettingsEvent
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val isTesting = MutableStateFlow(false)
    private val connectionResult = MutableStateFlow<ConnectionCheckResult?>(null)
    private val maskedPreview = MutableStateFlow(container.apiKeyVault.getMaskedPreview())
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

    val uiState: StateFlow<SettingsUiState> = combine(
        container.settingsStore.settingsFlow,
        keyFlow,
        container.repository.observeMonthlyTokenUsage(),
        container.repository.observeAllTimeTokenUsage()
    ) { settings, keyMeta, monthly, allTime ->
        SettingsUiState(
            settings = settings,
            hasApiKey = keyMeta.hasKey,
            maskedApiKey = keyMeta.masked,
            isTestingConnection = keyMeta.testing,
            connectionResult = keyMeta.testResult,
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
    }

    fun clearApiKey() {
        container.apiKeyVault.clearApiKey()
        maskedPreview.value = ""
        connectionResult.value = null
    }

    fun testConnection(pendingInputKey: String, modelId: String) {
        viewModelScope.launch {
            isTesting.value = true
            connectionResult.value = null
            val keyToTest = pendingInputKey.trim().ifEmpty { container.apiKeyVault.getApiKey() }
            val result = container.repository.testApiConnection(keyToTest, modelId)
            connectionResult.value = result
            isTesting.value = false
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

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
