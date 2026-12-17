package com.example.avatar

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AvatarState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

enum class AvatarExpression {
    NEUTRAL,
    ATTENTIVE,
    ANALYTICAL,
    CONFIDENT,
    FRIENDLY,
    ALERT
}

data class AvatarRenderTelemetry(
    val modelSource: String = "assets/models/zak_avatar.glb",
    val isGlbLoaded: Boolean = false,
    val isFallbackPlaceholder: Boolean = false,
    val nodeCount: Int = 0,
    val triangleCount: Int = 0
)

/**
 * Lip-synchronization integration point for Stage 1 text-cadence envelopes
 * and Stage 2 real-time TTS / Gemini Live audio PCM energy.
 */
class LipSyncDriver {
    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    fun feedAudioAmplitude(value: Float) {
        _amplitude.value = value.coerceIn(0f, 1f)
    }

    fun reset() {
        _amplitude.value = 0f
    }
}

/**
 * Reusable 3D Avatar Renderer abstraction decoupled from UI composables.
 */
interface AvatarRenderer {
    val telemetry: StateFlow<AvatarRenderTelemetry>
    fun setAvatarState(state: AvatarState)
    fun setExpression(expression: AvatarExpression)
    fun setLipSyncAmplitude(amplitude: Float)
    fun setOrbitOffset(yawDeltaDeg: Float, pitchDeltaDeg: Float)
    fun resetOrbit()
}
