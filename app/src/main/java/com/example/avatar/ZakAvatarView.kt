package com.example.avatar

import android.graphics.PixelFormat
import android.opengl.GLSurfaceView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HoloTeal
import com.example.ui.theme.StatusWarning
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ZakAvatarStage(
    avatarState: AvatarState,
    expression: AvatarExpression,
    lipSyncAmplitude: Float,
    stateLabel: String,
    enable3dAvatar: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(context) { ZakGlRenderer(context) }
    val telemetry by renderer.telemetry.collectAsStateWithLifecycle()

    LaunchedEffect(avatarState) {
        renderer.setAvatarState(avatarState)
    }
    LaunchedEffect(expression) {
        renderer.setExpression(expression)
    }
    LaunchedEffect(lipSyncAmplitude) {
        renderer.setLipSyncAmplitude(lipSyncAmplitude)
    }

    val glSurfaceView = remember(context, enable3dAvatar) {
        if (!enable3dAvatar) null else {
            GLSurfaceView(context).apply {
                setEGLContextClientVersion(3)
                setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                holder.setFormat(PixelFormat.TRANSLUCENT)
                setZOrderOnTop(false)
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            }
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceView?.onResume()
                Lifecycle.Event.ON_PAUSE -> glSurfaceView?.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glSurfaceView?.onPause()
        }
    }

    val transition = rememberInfiniteTransition(label = "holoStage")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "holoPulse"
    )
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(9000),
            repeatMode = RepeatMode.Restart
        ),
        label = "holoSweep"
    )

    val stateAccent = when (avatarState) {
        AvatarState.IDLE -> ElectricCyan
        AvatarState.LISTENING -> HoloTeal
        AvatarState.THINKING -> ElectricBlue
        AvatarState.SPEAKING -> ElectricCyan
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    renderer.setOrbitOffset(
                        yawDeltaDeg = dragAmount.x * 0.25f,
                        pitchDeltaDeg = dragAmount.y * 0.15f
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Holographic Floor & Orbital Emitter Ring
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension * 0.36f) * (if (avatarState == AvatarState.IDLE) 1f else pulse)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        stateAccent.copy(alpha = 0.22f + 0.16f * lipSyncAmplitude),
                        ElectricBlue.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.45f
                ),
                radius = baseRadius * 1.45f,
                center = center
            )

            drawCircle(
                color = stateAccent.copy(alpha = 0.32f),
                radius = baseRadius * 1.05f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            val rad = Math.toRadians(sweepAngle.toDouble())
            val orbDot = Offset(
                x = center.x + (cos(rad) * baseRadius * 1.05f).toFloat(),
                y = center.y + (sin(rad) * baseRadius * 1.05f).toFloat()
            )
            drawCircle(
                color = stateAccent,
                radius = 4.dp.toPx(),
                center = orbDot
            )
        }

        if (enable3dAvatar && glSurfaceView != null) {
            AndroidView(
                factory = { glSurfaceView },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Reusable placeholder mode when 3D rendering is disabled in Admin config
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .size(180.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(ElectricCyan.copy(alpha = 0.25f), Color(0xAA081022))
                        )
                    )
                    .border(1.5.dp, ElectricCyan.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "ZAK hologram placeholder",
                    tint = ElectricCyan,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "ZAK 3D",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ElectricCyan
                )
                Text(
                    text = "Low-Power Mode",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Bottom HUD Label Overlay
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xCC081226),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = stateAccent.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(50)
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(stateAccent)
                    )
                    Text(
                        text = "ZAK • $stateLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF0F6FF)
                    )
                    if (enable3dAvatar && telemetry.isGlbLoaded) {
                        Icon(
                            imageVector = Icons.Rounded.ViewInAr,
                            contentDescription = "Interactive 3D GLB model",
                            tint = stateAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    } else if (telemetry.isFallbackPlaceholder) {
                        Text(
                            text = "FALLBACK",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarning
                        )
                    }
                }
            }
        }
    }
}
