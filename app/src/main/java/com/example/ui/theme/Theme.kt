package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MindSpaceColors(
    val verifiedBadge: Color,
    val voiceAccent: Color,
    val subtleBorder: Color,
    val cardSurface: Color,
    val inputPill: Color,
    val isDark: Boolean
)

val LocalMindSpaceColors = staticCompositionLocalOf {
    MindSpaceColors(
        verifiedBadge = VerifiedBlue,
        voiceAccent = VoiceEmerald,
        subtleBorder = LightOutline,
        cardSurface = LightSurface,
        inputPill = LightSurface,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = BrandTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EEF3),
    onPrimaryContainer = BrandTealDeep,
    secondary = AccentEmerald,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF064E3B),
    tertiary = VerifiedBlue,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFE9EEF3),
    error = AccentError,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandTealBright,
    onPrimary = Color(0xFF00242C),
    primaryContainer = Color(0xFF0A3944),
    onPrimaryContainer = Color(0xFFB8EDF7),
    secondary = VoiceEmerald,
    onSecondary = Color(0xFF002917),
    secondaryContainer = Color(0xFF0A3222),
    onSecondaryContainer = VoiceMint,
    tertiary = VerifiedBlueDark,
    onTertiary = Color(0xFF042636),
    background = DarkBg,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1C2B29),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val MindSpaceShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MindSpaceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extras = MindSpaceColors(
        verifiedBadge = if (darkTheme) VerifiedBlueDark else VerifiedBlue,
        voiceAccent = VoiceEmerald,
        subtleBorder = if (darkTheme) DarkOutline else LightOutline,
        cardSurface = if (darkTheme) DarkSurface else LightSurface,
        inputPill = if (darkTheme) DarkSurfaceVariant else LightSurface,
        isDark = darkTheme
    )

    CompositionLocalProvider(LocalMindSpaceColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = MindSpaceShapes,
            content = content
        )
    }
}

object MindSpaceTokens {
    val colors: MindSpaceColors
        @Composable get() = LocalMindSpaceColors.current
}
