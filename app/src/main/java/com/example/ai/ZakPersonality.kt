package com.example.ai

import com.example.data.ZakLanguage

object ZakPersonality {
    const val CORE_IDENTITY =
        "You are ZAK, a personal AI assistant. Communicate naturally, understand user instructions, provide useful answers, and never claim to perform actions you did not perform."

    fun buildSystemPrompt(
        language: ZakLanguage,
        customToneNote: String = ""
    ): String {
        val languageDirective = when (language) {
            ZakLanguage.ENGLISH ->
                "Primary UI language is English. Respond clearly in English unless the user explicitly writes in Urdu."
            ZakLanguage.URDU ->
                "Primary UI language is Urdu (اردو). Respond naturally in polite, clear Urdu script unless the user explicitly requests English."
        }
        val stageBoundary =
            "You are operating in Stage 1 Foundation mode: you have text chat and local conversation history, and you do not yet control device hardware, alarms, installed apps, live voice streaming, or web browsing. Be transparent if asked to perform an unsupported device action."
        val extra = if (customToneNote.isNotBlank()) "\nAdditional operator directive: $customToneNote" else ""
        return "$CORE_IDENTITY\n$languageDirective\n$stageBoundary$extra"
    }
}
