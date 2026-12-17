package com.example.avatar

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * OpenGL ES 3.0 3D Holographic Renderer for ZAK AI.
 * Loads assets/models/zak_avatar.glb and renders articulated nodes with Fresnel rim glow,
 * eye blinking, facial expression color temperature, lip-sync jaw motion, and orbital rings.
 */
class ZakGlRenderer(
    private val context: Context,
    private val modelAssetPath: String = DEFAULT_ASSET_PATH
) : GLSurfaceView.Renderer, AvatarRenderer {

    private data class GpuNode(
        val meta: GlbNodeMesh,
        val posBuffer: FloatBuffer,
        val normBuffer: FloatBuffer,
        val indexBuffer: ShortBuffer,
        val indexCount: Int
    )

    private val _telemetry = MutableStateFlow(AvatarRenderTelemetry(modelSource = modelAssetPath))
    override val telemetry: StateFlow<AvatarRenderTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var currentState: AvatarState = AvatarState.IDLE

    @Volatile
    private var currentExpression: AvatarExpression = AvatarExpression.NEUTRAL

    @Volatile
    private var lipSyncAmplitude: Float = 0f

    @Volatile
    private var userYawDeg: Float = 0f

    @Volatile
    private var userPitchDeg: Float = 0f

    private var gpuNodes: List<GpuNode> = emptyList()
    private var shaderProgram: Int = 0

    private var uMvpMatrixLoc: Int = -1
    private var uModelMatrixLoc: Int = -1
    private var uCameraPosLoc: Int = -1
    private var uBaseColorLoc: Int = -1
    private var uEmissiveColorLoc: Int = -1
    private var uTimeLoc: Int = -1
    private var uEnergyLoc: Int = -1

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var startTimeNs: Long = System.nanoTime()

    override fun setAvatarState(state: AvatarState) {
        currentState = state
    }

    override fun setExpression(expression: AvatarExpression) {
        currentExpression = expression
    }

    override fun setLipSyncAmplitude(amplitude: Float) {
        lipSyncAmplitude = amplitude.coerceIn(0f, 1f)
    }

    override fun setOrbitOffset(yawDeltaDeg: Float, pitchDeltaDeg: Float) {
        userYawDeg = (userYawDeg + yawDeltaDeg).coerceIn(-65f, 65f)
        userPitchDeg = (userPitchDeg + pitchDeltaDeg).coerceIn(-25f, 25f)
    }

    override fun resetOrbit() {
        userYawDeg = 0f
        userPitchDeg = 0f
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        shaderProgram = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        uMvpMatrixLoc = GLES30.glGetUniformLocation(shaderProgram, "uMvpMatrix")
        uModelMatrixLoc = GLES30.glGetUniformLocation(shaderProgram, "uModelMatrix")
        uCameraPosLoc = GLES30.glGetUniformLocation(shaderProgram, "uCameraPos")
        uBaseColorLoc = GLES30.glGetUniformLocation(shaderProgram, "uBaseColor")
        uEmissiveColorLoc = GLES30.glGetUniformLocation(shaderProgram, "uEmissiveColor")
        uTimeLoc = GLES30.glGetUniformLocation(shaderProgram, "uTime")
        uEnergyLoc = GLES30.glGetUniformLocation(shaderProgram, "uEnergy")

        val glbModel = loadGlbOrFallback()
        gpuNodes = glbModel.nodes.map { node ->
            GpuNode(
                meta = node,
                posBuffer = toFloatBuffer(node.positions),
                normBuffer = toFloatBuffer(node.normals),
                indexBuffer = toShortBuffer(node.indices),
                indexCount = node.indices.size
            )
        }
        _telemetry.value = AvatarRenderTelemetry(
            modelSource = modelAssetPath,
            isGlbLoaded = !glbModel.isFallbackPlaceholder,
            isFallbackPlaceholder = glbModel.isFallbackPlaceholder,
            nodeCount = glbModel.nodes.size,
            triangleCount = glbModel.totalTriangles
        )
        startTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        val ratio = if (height > 0) width.toFloat() / height.toFloat() else 1f
        Matrix.perspectiveM(projMatrix, 0, 38f, ratio, 0.2f, 20f)
        Matrix.setLookAtM(
            viewMatrix, 0,
            0f, 0.14f, 2.75f,
            0f, 0.04f, 0f,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        if (shaderProgram == 0 || gpuNodes.isEmpty()) return

        val t = ((System.nanoTime() - startTimeNs) / 1_000_000_000.0).toFloat()
        val state = currentState
        val expr = currentExpression
        val amp = lipSyncAmplitude

        GLES30.glUseProgram(shaderProgram)
        GLES30.glUniform3f(uCameraPosLoc, 0f, 0.14f, 2.75f)
        GLES30.glUniform1f(uTimeLoc, t)

        val energy = when (state) {
            AvatarState.IDLE -> 0.35f + 0.12f * sin(t * 1.6f)
            AvatarState.LISTENING -> 0.72f + 0.20f * sin(t * 4.5f)
            AvatarState.THINKING -> 0.85f + 0.15f * sin(t * 6.5f)
            AvatarState.SPEAKING -> 0.65f + 0.35f * amp
        }
        GLES30.glUniform1f(uEnergyLoc, energy)

        // Global float & breathing
        val hoverY = 0.032f * sin(t * 1.4f)
        val breatheScale = 1f + 0.014f * sin(t * 1.7f)

        // Head kinematics driven by state + expression
        val baseYaw = when (state) {
            AvatarState.IDLE -> 5.5f * sin(t * 0.55f)
            AvatarState.LISTENING -> 2.5f * sin(t * 1.1f)
            AvatarState.THINKING -> 12f * sin(t * 0.9f)
            AvatarState.SPEAKING -> 4.5f * sin(t * 2.1f)
        }
        val basePitch = when (state) {
            AvatarState.IDLE -> 2.0f * sin(t * 0.8f)
            AvatarState.LISTENING -> -4.5f // attentive lean forward
            AvatarState.THINKING -> -6.0f + 2.5f * cos(t * 1.4f)
            AvatarState.SPEAKING -> -2.0f + 3.5f * amp
        }
        val headRoll = when (state) {
            AvatarState.THINKING -> 5.5f * sin(t * 0.7f)
            AvatarState.LISTENING -> 3.0f
            else -> 1.2f * sin(t * 0.6f)
        }

        // Natural blink cycle every ~3.8 seconds
        val blinkPhase = t % 3.8f
        val eyeScaleY = if (blinkPhase > 3.65f) {
            val p = (blinkPhase - 3.65f) / 0.15f
            (1f - sin(p * PI).toFloat()).coerceIn(0.08f, 1f)
        } else {
            when (expr) {
                AvatarExpression.ANALYTICAL -> 0.82f
                AvatarExpression.FRIENDLY -> 1.05f
                else -> 1.0f
            }
        }

        // Expression tint modifier
        val exprTint = when (expr) {
            AvatarExpression.NEUTRAL -> floatArrayOf(1.0f, 1.0f, 1.0f)
            AvatarExpression.ATTENTIVE -> floatArrayOf(0.85f, 1.12f, 1.15f)
            AvatarExpression.ANALYTICAL -> floatArrayOf(0.75f, 0.95f, 1.25f)
            AvatarExpression.CONFIDENT -> floatArrayOf(0.90f, 1.10f, 1.05f)
            AvatarExpression.FRIENDLY -> floatArrayOf(0.80f, 1.20f, 1.05f)
            AvatarExpression.ALERT -> floatArrayOf(1.30f, 0.80f, 0.65f)
        }

        for (node in gpuNodes) {
            val name = node.meta.name
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, hoverY, 0f)
            Matrix.rotateM(modelMatrix, 0, userYawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, userPitchDeg, 1f, 0f, 0f)

            when (name) {
                "Torso" -> {
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1],
                        node.meta.translation[2]
                    )
                    Matrix.scaleM(modelMatrix, 0, breatheScale, breatheScale, breatheScale)
                }
                "Neck" -> {
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1],
                        node.meta.translation[2]
                    )
                    Matrix.rotateM(modelMatrix, 0, baseYaw * 0.35f, 0f, 1f, 0f)
                }
                "Head", "NeuralCrown" -> {
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1],
                        node.meta.translation[2]
                    )
                    Matrix.rotateM(modelMatrix, 0, baseYaw, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, basePitch, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, headRoll, 0f, 0f, 1f)
                }
                "Jaw" -> {
                    val jawDrop = if (state == AvatarState.SPEAKING) {
                        -0.045f * amp
                    } else {
                        0f
                    }
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1] + jawDrop,
                        node.meta.translation[2]
                    )
                    Matrix.rotateM(modelMatrix, 0, baseYaw, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, basePitch + (10f * amp), 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, headRoll, 0f, 0f, 1f)
                }
                "LeftEye", "RightEye" -> {
                    Matrix.rotateM(modelMatrix, 0, baseYaw, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, basePitch, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, headRoll, 0f, 0f, 1f)
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1],
                        node.meta.translation[2]
                    )
                    Matrix.scaleM(modelMatrix, 0, 1f, eyeScaleY, 1f)
                }
                "HoloRingInner" -> {
                    val speed = if (state == AvatarState.THINKING) 58f else 22f
                    val pulse = 1f + if (state == AvatarState.LISTENING) 0.06f * abs(sin(t * 4f)) else 0f
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1],
                        node.meta.translation[2]
                    )
                    Matrix.rotateM(modelMatrix, 0, 16f, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, t * speed, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, pulse, 1f, pulse)
                }
                "HoloRingOuter" -> {
                    val speed = if (state == AvatarState.THINKING) -42f else -14f
                    val pulse = 1f + if (state == AvatarState.SPEAKING) 0.07f * amp else 0f
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1],
                        node.meta.translation[2]
                    )
                    Matrix.rotateM(modelMatrix, 0, -18f, 0f, 0f, 1f)
                    Matrix.rotateM(modelMatrix, 0, t * speed, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, pulse, 1f, pulse)
                }
                else -> {
                    Matrix.translateM(
                        modelMatrix, 0,
                        node.meta.translation[0],
                        node.meta.translation[1],
                        node.meta.translation[2]
                    )
                }
            }

            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uMvpMatrixLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniformMatrix4fv(uModelMatrixLoc, 1, false, modelMatrix, 0)

            val bc = node.meta.baseColor
            val em = node.meta.emissiveColor
            GLES30.glUniform4f(
                uBaseColorLoc,
                (bc[0] * exprTint[0]).coerceIn(0f, 1f),
                (bc[1] * exprTint[1]).coerceIn(0f, 1f),
                (bc[2] * exprTint[2]).coerceIn(0f, 1f),
                bc[3]
            )
            GLES30.glUniform3f(
                uEmissiveColorLoc,
                (em[0] * exprTint[0]).coerceIn(0f, 1.5f),
                (em[1] * exprTint[1]).coerceIn(0f, 1.5f),
                (em[2] * exprTint[2]).coerceIn(0f, 1.5f)
            )

            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 0, node.posBuffer)

            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 0, node.normBuffer)

            GLES30.glDrawElements(
                GLES30.GL_TRIANGLES,
                node.indexCount,
                GLES30.GL_UNSIGNED_SHORT,
                node.indexBuffer
            )

            GLES30.glDisableVertexAttribArray(0)
            GLES30.glDisableVertexAttribArray(1)
        }
    }

    private fun loadGlbOrFallback(): GlbModel {
        return runCatching {
            context.assets.open(modelAssetPath).use { stream ->
                GlbParser.parse(stream).getOrThrow()
            }
        }.getOrElse {
            PlaceholderAvatarMeshBuilder.buildFallbackModel()
        }
    }

    private fun toFloatBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(arr)
                position(0)
            }

    private fun toShortBuffer(arr: ShortArray): ShortBuffer =
        ByteBuffer.allocateDirect(arr.size * 2)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
            .apply {
                put(arr)
                position(0)
            }

    private fun buildProgram(vertSrc: String, fragSrc: String): Int {
        val vShader = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vShader)
        GLES30.glAttachShader(program, fShader)
        GLES30.glLinkProgram(program)
        GLES30.glDeleteShader(vShader)
        GLES30.glDeleteShader(fShader)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        return shader
    }

    companion object {
        const val DEFAULT_ASSET_PATH = "models/zak_avatar.glb"

        private val VERTEX_SHADER = """
            #version 300 es
            layout(location = 0) in vec3 aPosition;
            layout(location = 1) in vec3 aNormal;
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            out vec3 vWorldPos;
            out vec3 vWorldNormal;
            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        private val FRAGMENT_SHADER = """
            #version 300 es
            precision mediump float;
            in vec3 vWorldPos;
            in vec3 vWorldNormal;
            uniform vec3 uCameraPos;
            uniform vec4 uBaseColor;
            uniform vec3 uEmissiveColor;
            uniform float uTime;
            uniform float uEnergy;
            out vec4 fragColor;
            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(vec3(0.45, 0.85, 0.90));
                float diff = max(dot(N, L), 0.15);
                vec3 H = normalize(L + V);
                float spec = pow(max(dot(N, H), 0.0), 28.0);
                float fresnel = pow(1.0 - max(dot(N, V), 0.0), 2.3);
                float scanline = 0.88 + 0.12 * sin(vWorldPos.y * 42.0 - uTime * 4.5);
                vec3 holoRim = vec3(0.0, 0.90, 1.0) * fresnel * (0.75 + 0.55 * uEnergy);
                vec3 lit = uBaseColor.rgb * diff + vec3(0.4, 0.9, 1.0) * spec * 0.45;
                vec3 finalRgb = (lit + uEmissiveColor * (0.65 + 0.35 * uEnergy) + holoRim) * scanline;
                float alpha = clamp(uBaseColor.a * (0.72 + 0.28 * fresnel), 0.45, 1.0);
                fragColor = vec4(finalRgb, alpha);
            }
        """.trimIndent()
    }
}
