package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LunyxDarkColorScheme = darkColorScheme(
    primary = TeamCtDefault,
    onPrimary = BgObsidian,
    primaryContainer = Color(0xFF142B47),
    onPrimaryContainer = Color(0xFFCCE5FF),
    secondary = TeamTDefault,
    onSecondary = BgObsidian,
    secondaryContainer = Color(0xFF3E2A12),
    onSecondaryContainer = Color(0xFFFFE1B3),
    tertiary = StatusLive,
    onTertiary = BgObsidian,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = BgObsidian,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceCard,
    surfaceContainerHigh = SurfaceElevated,
    surfaceContainerHighest = Color(0xFF222D40),
    outline = BorderHairline,
    outlineVariant = BorderSubtle,
    error = StatusError,
    onError = BgObsidian
)

private fun Color(value: Long) = androidx.compose.ui.graphics.Color(value)

val LunyxShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun LunyxTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LunyxDarkColorScheme,
        typography = AppTypography,
        shapes = LunyxShapes,
        content = content
    )
}
