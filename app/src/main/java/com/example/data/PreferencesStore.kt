package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.ai.GeminiRepository
import com.example.auth.KeystoreCryptoManager
import com.example.ui.theme.ZakThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zakDataStore: DataStore<Preferences> by preferencesDataStore(name = "zak_ai_prefs")

class PreferencesStore(
    private val context: Context,
    private val cryptoManager: KeystoreCryptoManager
) {
    private object Keys {
        val MODEL_ID = stringPreferencesKey("model_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val PARTICLES_ENABLED = booleanPreferencesKey("particles_enabled")
        val ENCRYPTED_API_KEY = stringPreferencesKey("encrypted_gemini_api_key")

        // Offline Admin Settings
        val ADMIN_TEMPERATURE = floatPreferencesKey("admin_temperature")
        val ADMIN_MAX_TOKENS = intPreferencesKey("admin_max_tokens")
        val ADMIN_CONTEXT_WINDOW = intPreferencesKey("admin_context_window")
        val ADMIN_TONE_DIRECTIVE = stringPreferencesKey("admin_tone_directive")
        val ADMIN_TIMEOUT_MINUTES = intPreferencesKey("admin_timeout_minutes")
        val ADMIN_ENABLE_3D_AVATAR = booleanPreferencesKey("admin_enable_3d_avatar")
        val ADMIN_ENABLE_VOICE_PREVIEW = booleanPreferencesKey("admin_enable_voice_preview")
        val ADMIN_ENABLE_MEMORY_PREVIEW = booleanPreferencesKey("admin_enable_memory_preview")
        val ADMIN_ENABLE_TOOLS_PREVIEW = booleanPreferencesKey("admin_enable_tools_preview")
    }

    val preferencesFlow: Flow<ZakPreferences> = context.zakDataStore.data.map { prefs ->
        ZakPreferences(
            selectedModel = ZakModelOption.fromModelId(prefs[Keys.MODEL_ID]),
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ZakThemeMode.entries.firstOrNull { it.name == name }
            } ?: ZakThemeMode.MIDNIGHT_CYBER,
            language = ZakLanguage.fromCode(prefs[Keys.LANGUAGE_CODE]),
            saveConversationHistory = prefs[Keys.SAVE_HISTORY] ?: true,
            holographicParticlesEnabled = prefs[Keys.PARTICLES_ENABLED] ?: true,
            hasCustomEncryptedApiKey = !prefs[Keys.ENCRYPTED_API_KEY].isNullOrBlank()
        )
    }

    val adminConfigFlow: Flow<AdminConfig> = context.zakDataStore.data.map { prefs ->
        AdminConfig(
            temperature = prefs[Keys.ADMIN_TEMPERATURE] ?: 0.7f,
            maxOutputTokens = prefs[Keys.ADMIN_MAX_TOKENS] ?: 2048,
            contextWindowMessages = prefs[Keys.ADMIN_CONTEXT_WINDOW] ?: 20,
            customToneDirective = prefs[Keys.ADMIN_TONE_DIRECTIVE] ?: "",
            adminTimeoutMinutes = prefs[Keys.ADMIN_TIMEOUT_MINUTES] ?: 5,
            enable3dAvatar = prefs[Keys.ADMIN_ENABLE_3D_AVATAR] ?: true,
            enableVoiceModulePreview = prefs[Keys.ADMIN_ENABLE_VOICE_PREVIEW] ?: true,
            enableMemoryArchitecturePreview = prefs[Keys.ADMIN_ENABLE_MEMORY_PREVIEW] ?: true,
            enableDeviceToolsPreview = prefs[Keys.ADMIN_ENABLE_TOOLS_PREVIEW] ?: true
        )
    }

    suspend fun setModel(model: ZakModelOption) {
        context.zakDataStore.edit { it[Keys.MODEL_ID] = model.modelId }
    }

    suspend fun setThemeMode(mode: ZakThemeMode) {
        context.zakDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: ZakLanguage) {
        context.zakDataStore.edit { it[Keys.LANGUAGE_CODE] = language.code }
    }

    suspend fun setSaveConversationHistory(enabled: Boolean) {
        context.zakDataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun setParticlesEnabled(enabled: Boolean) {
        context.zakDataStore.edit { it[Keys.PARTICLES_ENABLED] = enabled }
    }

    suspend fun saveGeminiApiKey(rawKey: String): Result<Unit> {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) {
            context.zakDataStore.edit { it.remove(Keys.ENCRYPTED_API_KEY) }
            return Result.success(Unit)
        }
        val encrypted = cryptoManager.encrypt(trimmed)
        return encrypted.map { cipherText ->
            context.zakDataStore.edit { it[Keys.ENCRYPTED_API_KEY] = cipherText }
        }
    }

    suspend fun clearCustomGeminiApiKey() {
        context.zakDataStore.edit { it.remove(Keys.ENCRYPTED_API_KEY) }
    }

    suspend fun resolveEffectiveGeminiApiKey(): String {
        val encrypted = context.zakDataStore.data.first()[Keys.ENCRYPTED_API_KEY]
        if (!encrypted.isNullOrBlank()) {
            val decrypted = cryptoManager.decrypt(encrypted).getOrNull()?.trim()
            if (!decrypted.isNullOrEmpty()) return decrypted
        }
        val buildKey = BuildConfig.GEMINI_API_KEY.trim()
        return if (buildKey.isNotEmpty() && buildKey != GeminiRepository.PLACEHOLDER_KEY) {
            buildKey
        } else {
            ""
        }
    }

    suspend fun hasEffectiveApiKey(): Boolean = resolveEffectiveGeminiApiKey().isNotBlank()

    suspend fun updateAdminConfig(config: AdminConfig) {
        context.zakDataStore.edit { prefs ->
            prefs[Keys.ADMIN_TEMPERATURE] = config.temperature.coerceIn(0.0f, 1.5f)
            prefs[Keys.ADMIN_MAX_TOKENS] = config.maxOutputTokens.coerceIn(256, 8192)
            prefs[Keys.ADMIN_CONTEXT_WINDOW] = config.contextWindowMessages.coerceIn(2, 50)
            prefs[Keys.ADMIN_TONE_DIRECTIVE] = config.customToneDirective.take(300)
            prefs[Keys.ADMIN_TIMEOUT_MINUTES] = config.adminTimeoutMinutes.coerceIn(1, 30)
            prefs[Keys.ADMIN_ENABLE_3D_AVATAR] = config.enable3dAvatar
            prefs[Keys.ADMIN_ENABLE_VOICE_PREVIEW] = config.enableVoiceModulePreview
            prefs[Keys.ADMIN_ENABLE_MEMORY_PREVIEW] = config.enableMemoryArchitecturePreview
            prefs[Keys.ADMIN_ENABLE_TOOLS_PREVIEW] = config.enableDeviceToolsPreview
        }
    }

    suspend fun resetAllPreferences() {
        context.zakDataStore.edit { it.clear() }
    }
}
