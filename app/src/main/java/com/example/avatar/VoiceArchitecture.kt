package com.example.avatar

/**
 * Stage 2 & Stage 5 Voice Architecture Contracts.
 * Prepared integration interfaces for:
 * - Android SpeechRecognizer
 * - Android TextToSpeech + lip-sync feedback
 * - Wake word ("Hey ZAK")
 * - Gemini Live bi-directional audio streaming & interruption
 *
 * Stage 1 does NOT simulate or fake live voice recognition.
 */
enum class VoiceModuleStatus(val label: String) {
    STAGE_2_ARCHITECTURE_READY("Stage 2 Architecture Staged"),
    SPEECH_RECOGNIZER_BOUND("SpeechRecognizer Contract Ready"),
    TTS_LIPSYNC_HOOK_READY("TextToSpeech -> LipSync Hook Ready"),
    WAKE_WORD_STAGE_5("Wake Word 'Hey ZAK' (Stage 5)"),
    GEMINI_LIVE_STAGE_2("Gemini Live Duplex Audio (Stage 2)")
}

sealed interface VoiceEvent {
    data class PartialTranscript(val text: String) : VoiceEvent
    data class FinalTranscript(val text: String) : VoiceEvent
    data class AudioEnergy(val rmsNormalized: Float) : VoiceEvent
    data object InterruptedByUser : VoiceEvent
    data class Error(val reason: String) : VoiceEvent
}

interface SpeechRecognizerBridge {
    fun isDeviceRecognitionAvailable(): Boolean
    fun startListening(languageTag: String, onEvent: (VoiceEvent) -> Unit)
    fun stopListening()
}

interface TextToSpeechBridge {
    fun speak(text: String, languageTag: String, lipSyncDriver: LipSyncDriver)
    fun stopSpeaking()
}

interface WakeWordDetectorPort {
    val wakePhrase: String get() = "Hey ZAK"
    fun armWakeWordDetection(onDetected: () -> Unit)
    fun disarm()
}

interface GeminiLiveSessionPort {
    suspend fun openLiveSession(modelId: String)
    suspend fun sendPcmAudioFrame(frame: ByteArray)
    suspend fun interruptOutput()
    suspend fun closeLiveSession()
}

data class VoiceCapabilityOverview(
    val title: String,
    val stage: String,
    val status: String
)

object VoiceArchitectureCatalog {
    fun getOverview(): List<VoiceCapabilityOverview> = listOf(
        VoiceCapabilityOverview(
            title = "Android SpeechRecognizer",
            stage = "Stage 2",
            status = "Interface Ready (No Stage 1 Mic Capture)"
        ),
        VoiceCapabilityOverview(
            title = "Android TextToSpeech + LipSync",
            stage = "Stage 2",
            status = "LipSyncDriver Hook Wired"
        ),
        VoiceCapabilityOverview(
            title = "Gemini Live Full-Duplex",
            stage = "Stage 2",
            status = "Session & Interrupt Contract Staged"
        ),
        VoiceCapabilityOverview(
            title = "Wake Word 'Hey ZAK'",
            stage = "Stage 5",
            status = "Foreground Service Architecture Planned"
        )
    )
}
