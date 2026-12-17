package com.example.data

import com.example.ui.theme.ZakThemeMode

enum class ZakLanguage(val code: String, val displayName: String, val nativeName: String) {
    ENGLISH("en", "English", "English"),
    URDU("ur", "Urdu", "اردو");

    companion object {
        fun fromCode(code: String?): ZakLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class ZakModelOption(
    val modelId: String,
    val label: String,
    val description: String
) {
    GEMINI_2_5_FLASH(
        modelId = "gemini-2.5-flash",
        label = "Gemini 2.5 Flash",
        description = "Balanced speed and reasoning (Recommended)"
    ),
    GEMINI_2_5_PRO(
        modelId = "gemini-2.5-pro",
        label = "Gemini 2.5 Pro",
        description = "Advanced analysis and complex instructions"
    ),
    GEMINI_2_0_FLASH(
        modelId = "gemini-2.0-flash",
        label = "Gemini 2.0 Flash",
        description = "Lightweight low-latency fallback"
    );

    companion object {
        fun fromModelId(id: String?): ZakModelOption =
            entries.firstOrNull { it.modelId == id } ?: GEMINI_2_5_FLASH
    }
}

data class ZakPreferences(
    val selectedModel: ZakModelOption = ZakModelOption.GEMINI_2_5_FLASH,
    val themeMode: ZakThemeMode = ZakThemeMode.MIDNIGHT_CYBER,
    val language: ZakLanguage = ZakLanguage.ENGLISH,
    val saveConversationHistory: Boolean = true,
    val holographicParticlesEnabled: Boolean = true,
    val hasCustomEncryptedApiKey: Boolean = false
)

data class AdminConfig(
    val temperature: Float = 0.7f,
    val maxOutputTokens: Int = 2048,
    val contextWindowMessages: Int = 20,
    val customToneDirective: String = "",
    val adminTimeoutMinutes: Int = 5,
    val enable3dAvatar: Boolean = true,
    val enableVoiceModulePreview: Boolean = true,
    val enableMemoryArchitecturePreview: Boolean = true,
    val enableDeviceToolsPreview: Boolean = true
)
