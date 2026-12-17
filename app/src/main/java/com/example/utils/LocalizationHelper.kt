package com.example.utils

import com.example.data.ZakLanguage

data class ZakStrings(
    val brandTitle: String,
    val assistantSubtitle: String,
    val homeWelcomeTitle: String,
    val homeWelcomeBody: String,
    val inputPlaceholder: String,
    val send: String,
    val retry: String,
    val newChat: String,
    val clearChat: String,
    val delete: String,
    val clearAllHistory: String,
    val noHistoryTitle: String,
    val noHistoryBody: String,
    val statusConnected: String,
    val statusKeyMissing: String,
    val statusOffline: String,
    val statusError: String,
    val stateIdle: String,
    val stateListening: String,
    val stateThinking: String,
    val stateSpeaking: String,
    val navHome: String,
    val navChat: String,
    val navHistory: String,
    val navSettings: String,
    val settingsTitle: String,
    val adminLoginTitle: String,
    val adminDashboardTitle: String,
    val voiceStage2Title: String,
    val voiceStage2Body: String,
    val isRtl: Boolean
)

object LocalizationHelper {
    private val english = ZakStrings(
        brandTitle = "ZAK AI",
        assistantSubtitle = "PERSONAL NEURAL ASSISTANT",
        homeWelcomeTitle = "ZAK Core Online",
        homeWelcomeBody = "Ask anything in English or Urdu. Your conversations stay saved locally on this device.",
        inputPlaceholder = "Message ZAK in English or Urdu...",
        send = "Send",
        retry = "Retry",
        newChat = "New Chat",
        clearChat = "Clear Chat",
        delete = "Delete",
        clearAllHistory = "Clear All History",
        noHistoryTitle = "No Saved Conversations",
        noHistoryBody = "Start a conversation with ZAK and it will appear here automatically.",
        statusConnected = "GEMINI READY",
        statusKeyMissing = "API KEY NEEDED",
        statusOffline = "OFFLINE",
        statusError = "LINK ERROR",
        stateIdle = "IDLE",
        stateListening = "LISTENING",
        stateThinking = "THINKING",
        stateSpeaking = "SPEAKING",
        navHome = "Home",
        navChat = "Chat",
        navHistory = "History",
        navSettings = "Settings",
        settingsTitle = "ZAK Settings",
        adminLoginTitle = "Operator Access",
        adminDashboardTitle = "Admin Command Deck",
        voiceStage2Title = "Voice Module — Stage 2 Ready",
        voiceStage2Body = "SpeechRecognizer, TextToSpeech, Hey ZAK wake word, and Gemini Live interfaces are staged for Stage 2. No simulated voice capture is active in Stage 1.",
        isRtl = false
    )

    private val urdu = ZakStrings(
        brandTitle = "ZAK AI",
        assistantSubtitle = "ذاتی اے آئی معاون",
        homeWelcomeTitle = "زیک سسٹم فعال ہے",
        homeWelcomeBody = "انگریزی یا اردو میں کوئی بھی سوال پوچھیں۔ آپ کی گفتگو آپ کے فون میں محفوظ رہتی ہے۔",
        inputPlaceholder = "زیک کو اردو یا انگریزی میں پیغام لکھیں...",
        send = "بھیجیں",
        retry = "دوبارہ کوشش",
        newChat = "نئی گفتگو",
        clearChat = "چیٹ صاف کریں",
        delete = "حذف کریں",
        clearAllHistory = "مکمل تاریخ صاف کریں",
        noHistoryTitle = "کوئی محفوظ گفتگو موجود نہیں",
        noHistoryBody = "زیک کے ساتھ گفتگو شروع کریں، وہ خودکار طور پر یہاں محفوظ ہو جائے گی۔",
        statusConnected = "جیمنائی تیار ہے",
        statusKeyMissing = "اے پی آئی کلید درکار ہے",
        statusOffline = "آف لائن",
        statusError = "رابطے میں خرابی",
        stateIdle = "تیار",
        stateListening = "سن رہا ہے",
        stateThinking = "سوچ رہا ہے",
        stateSpeaking = "بول رہا ہے",
        navHome = "ہوم",
        navChat = "چیٹ",
        navHistory = "تاریخ",
        navSettings = "ترتیبات",
        settingsTitle = "زیک ترتیبات",
        adminLoginTitle = "ایڈمن رسائی",
        adminDashboardTitle = "ایڈمن کنٹرول ڈیک",
        voiceStage2Title = "وائس ماڈیول — اسٹیج 2 کے لیے تیار",
        voiceStage2Body = "اسپیچ ریکگنیشن، ٹیکسٹ ٹو اسپیچ، ویک ورڈ اور جیمنائی لائیو انٹرفیس اسٹیج 2 کے لیے تیار کیے گئے ہیں۔ اسٹیج 1 میں نقلی آواز شامل نہیں ہے۔",
        isRtl = true
    )

    fun getStrings(language: ZakLanguage): ZakStrings = when (language) {
        ZakLanguage.ENGLISH -> english
        ZakLanguage.URDU -> urdu
    }
}
