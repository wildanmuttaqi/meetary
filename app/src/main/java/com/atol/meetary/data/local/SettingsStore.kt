package com.atol.meetary.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.atol.meetary.data.remote.GeminiModelCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.meetaryDataStore by preferencesDataStore(name = "meetary_settings")

data class UserSettings(
    val modelId: String = DEFAULT_MODEL_ID,
    val chunkDurationMinutes: Int = DEFAULT_CHUNK_MINUTES,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val appLanguage: AppLanguage = AppLanguage.ID,
    val summaryLanguage: SummaryLanguage = SummaryLanguage.FOLLOW_UI,
    val keepAudioFiles: Boolean = false,
    val defaultTemplate: MeetingTemplate = MeetingTemplate.GENERAL,
    val skipSilentChunks: Boolean = true,
    val glossaryTerms: String = "",
    val customBasePrompt: String = "",
    val biometricLockEnabled: Boolean = false
) {
    companion object {
        const val DEFAULT_MODEL_ID = GeminiModelCatalog.DEFAULT_MODEL_ID
        const val DEFAULT_CHUNK_MINUTES = 2
        val CHUNK_MINUTE_OPTIONS = listOf(1, 2, 3, 5)
    }
}

class SettingsStore(private val context: Context) {

    // Synchronous mirror for themePreference so Activity cold start never flashes light before DataStore loads.
    private val themeCachePrefs =
        context.applicationContext.getSharedPreferences("meetary_theme_cache", Context.MODE_PRIVATE)

    private object Keys {
        val MODEL_ID = stringPreferencesKey("model_id")
        val CHUNK_MINUTES = intPreferencesKey("chunk_minutes")
        val THEME = stringPreferencesKey("theme_preference")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SUMMARY_LANGUAGE = stringPreferencesKey("summary_language")
        val KEEP_AUDIO = booleanPreferencesKey("keep_audio_files")
        val DEFAULT_TEMPLATE = stringPreferencesKey("default_template")
        val SKIP_SILENT_CHUNKS = booleanPreferencesKey("skip_silent_chunks")
        val GLOSSARY_TERMS = stringPreferencesKey("glossary_terms")
        val CUSTOM_BASE_PROMPT = stringPreferencesKey("custom_base_prompt")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
    }

    val settingsFlow: Flow<UserSettings> = context.meetaryDataStore.data.map { prefs ->
        UserSettings(
            modelId = prefs[Keys.MODEL_ID]?.takeIf { it.isNotBlank() } ?: UserSettings.DEFAULT_MODEL_ID,
            chunkDurationMinutes = (prefs[Keys.CHUNK_MINUTES] ?: UserSettings.DEFAULT_CHUNK_MINUTES).coerceIn(1, 10),
            themePreference = prefs[Keys.THEME]?.let { raw ->
                runCatching { ThemePreference.valueOf(raw) }.getOrNull()
            } ?: ThemePreference.SYSTEM,
            appLanguage = prefs[Keys.APP_LANGUAGE]?.let { raw ->
                runCatching { AppLanguage.valueOf(raw) }.getOrNull()
            } ?: AppLanguage.ID,
            summaryLanguage = prefs[Keys.SUMMARY_LANGUAGE]?.let { raw ->
                runCatching { SummaryLanguage.valueOf(raw) }.getOrNull()
            } ?: SummaryLanguage.FOLLOW_UI,
            keepAudioFiles = prefs[Keys.KEEP_AUDIO] ?: false,
            defaultTemplate = prefs[Keys.DEFAULT_TEMPLATE]?.let { raw ->
                runCatching { MeetingTemplate.valueOf(raw) }.getOrNull()
            } ?: MeetingTemplate.GENERAL,
            skipSilentChunks = prefs[Keys.SKIP_SILENT_CHUNKS] ?: true,
            glossaryTerms = prefs[Keys.GLOSSARY_TERMS] ?: "",
            customBasePrompt = prefs[Keys.CUSTOM_BASE_PROMPT] ?: "",
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false
        )
    }

    fun getCachedThemePreference(): ThemePreference {
        val raw = themeCachePrefs.getString("theme_preference", null) ?: return ThemePreference.SYSTEM
        return runCatching { ThemePreference.valueOf(raw) }.getOrDefault(ThemePreference.SYSTEM)
    }

    suspend fun getCurrentSettings(): UserSettings = settingsFlow.first()

    suspend fun setModelId(modelId: String) {
        val cleaned = modelId.trim().ifEmpty { UserSettings.DEFAULT_MODEL_ID }
        context.meetaryDataStore.edit { it[Keys.MODEL_ID] = cleaned }
    }

    suspend fun setChunkDurationMinutes(minutes: Int) {
        context.meetaryDataStore.edit { it[Keys.CHUNK_MINUTES] = minutes.coerceIn(1, 10) }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        themeCachePrefs.edit().putString("theme_preference", theme.name).apply()
        context.meetaryDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.meetaryDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setSummaryLanguage(language: SummaryLanguage) {
        context.meetaryDataStore.edit { it[Keys.SUMMARY_LANGUAGE] = language.name }
    }

    suspend fun setKeepAudioFiles(keep: Boolean) {
        context.meetaryDataStore.edit { it[Keys.KEEP_AUDIO] = keep }
    }

    suspend fun setDefaultTemplate(template: MeetingTemplate) {
        context.meetaryDataStore.edit { it[Keys.DEFAULT_TEMPLATE] = template.name }
    }

    suspend fun setSkipSilentChunks(skip: Boolean) {
        context.meetaryDataStore.edit { it[Keys.SKIP_SILENT_CHUNKS] = skip }
    }

    suspend fun setGlossaryTerms(terms: String) {
        context.meetaryDataStore.edit { it[Keys.GLOSSARY_TERMS] = terms.trim() }
    }

    suspend fun setCustomBasePrompt(prompt: String) {
        context.meetaryDataStore.edit { it[Keys.CUSTOM_BASE_PROMPT] = prompt.trim() }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.meetaryDataStore.edit { it[Keys.BIOMETRIC_LOCK] = enabled }
    }
}
