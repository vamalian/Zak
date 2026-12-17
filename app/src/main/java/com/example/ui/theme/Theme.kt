package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ZakThemeMode {
    MIDNIGHT_CYBER,
    DEEP_OBSIDIAN,
    DAYLIGHT_TECH
}

private val MidnightCyberScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = ObsidianBlack,
    primaryContainer = Color(0xFF0A2A4A),
    onPrimaryContainer = NeonCyanGlow,
    secondary = ElectricBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF102349),
    onSecondaryContainer = TextPrimary,
    tertiary = HoloTeal,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = TextPrimary,
    surface = MidnightNavy,
    onSurface = TextPrimary,
    surfaceVariant = DeepSlateBlue,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = SubtleGlassBorder,
    error = StatusError,
    onError = Color.White
)

private val DeepObsidianScheme = darkColorScheme(
    primary = NeonCyanGlow,
    onPrimary = Color(0xFF020408),
    primaryContainer = Color(0xFF081C33),
    onPrimaryContainer = ElectricCyan,
    secondary = CobaltBlue,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF0B1426),
    onSecondaryContainer = TextPrimary,
    tertiary = HoloTeal,
    onTertiary = Color.Black,
    background = Color(0xFF020308),
    onBackground = TextPrimary,
    surface = Color(0xFF060A14),
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFF0B1324),
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    outlineVariant = SubtleGlassBorder,
    error = StatusError,
    onError = Color.White
)

private val DaylightTechScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6FF),
    onPrimaryContainer = LightTextPrimary,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightTextPrimary,
    tertiary = ElectricBlue,
    onTertiary = Color.White,
    background = LightMidnightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = Color(0x440066CC),
    outlineVariant = Color(0x220066CC),
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val ZakShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZakAiTheme(
    themeMode: ZakThemeMode = ZakThemeMode.MIDNIGHT_CYBER,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        ZakThemeMode.MIDNIGHT_CYBER -> MidnightCyberScheme
        ZakThemeMode.DEEP_OBSIDIAN -> DeepObsidianScheme
        ZakThemeMode.DAYLIGHT_TECH -> DaylightTechScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZakTypography,
        shapes = ZakShapes,
        content = content
    )
}
