package com.udyneos.kalenderhijriah.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Sage.Primary, onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EFE8), onPrimaryContainer = Color(0xFF17402E),
    secondary = Sage.Sand, onSecondary = Color.White,
    secondaryContainer = Color(0xFFF2E8DE), onSecondaryContainer = Color(0xFF5C4330),
    tertiary = Sage.Sand,
    background = Sage.Background, onBackground = Sage.Text,
    surface = Sage.Surface, onSurface = Sage.Text,
    surfaceVariant = Color(0xFFF0EEE8), onSurfaceVariant = Sage.Muted,
    surfaceContainerLowest = Sage.Surface, surfaceContainerLow = Sage.Surface, surfaceContainer = Sage.Surface,
    surfaceContainerHigh = Sage.Surface, surfaceContainerHighest = Color(0xFFE9E6DE),
    outline = Color(0xFF9AA09B), outlineVariant = Sage.Outline,
)

private val Dark = darkColorScheme(
    primary = Sage.PrimaryDark, onPrimary = Color(0xFF0C2A1D),
    primaryContainer = Color(0xFF213A2E), onPrimaryContainer = Color(0xFFCDE8DA),
    secondary = Sage.SandDark, onSecondary = Color(0xFF3A2A1C),
    secondaryContainer = Color(0xFF3A2F25), onSecondaryContainer = Color(0xFFEBDCCB),
    tertiary = Sage.SandDark,
    background = Sage.BackgroundDark, onBackground = Sage.TextDark,
    surface = Sage.SurfaceDark, onSurface = Sage.TextDark,
    surfaceVariant = Color(0xFF232826), onSurfaceVariant = Sage.MutedDark,
    surfaceContainerLowest = Sage.SurfaceDark, surfaceContainerLow = Sage.SurfaceDark, surfaceContainer = Sage.SurfaceDark,
    surfaceContainerHigh = Sage.SurfaceDark, surfaceContainerHighest = Color(0xFF2A302D),
    outline = Color(0xFF6E776F), outlineVariant = Sage.OutlineDark,
)

@Composable
fun HijriTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = AppTypography,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(22.dp),
        ),
        content = content,
    )
}
