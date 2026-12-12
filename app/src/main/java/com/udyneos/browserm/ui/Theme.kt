package com.udyneos.browserm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Material 3 tonal palette. The first ten fields keep the names the screens already use:
 * bg is the surface, surface is surfaceContainer, text is onSurface, dim is onSurfaceVariant,
 * accent is primary and rule is outlineVariant. The rest are the extra tonal steps the start page and dock need.
 */
@Immutable
class Palette(
    val bg: Color,
    val surface: Color,
    val text: Color,
    val dim: Color,
    val accent: Color,
    val onAccent: Color,
    val alert: Color,
    val safe: Color,
    val warn: Color,
    val rule: Color,
    val high: Color,
    val highest: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val safeContainer: Color,
)

val LightPalette = Palette(
    bg = Color(0xFFFAF8FF),
    surface = Color(0xFFEEEDF4),
    text = Color(0xFF1A1B21),
    dim = Color(0xFF44464F),
    accent = Color(0xFF4A5C92),
    onAccent = Color(0xFFFFFFFF),
    alert = Color(0xFFBA1A1A),
    safe = Color(0xFF1B6B5A),
    warn = Color(0xFF8A5A00),
    rule = Color(0xFFC5C6D0),
    high = Color(0xFFE8E7EF),
    highest = Color(0xFFE2E1E9),
    primaryContainer = Color(0xFFDCE1FF),
    onPrimaryContainer = Color(0xFF04174B),
    secondaryContainer = Color(0xFFDCE2F9),
    onSecondaryContainer = Color(0xFF151B2C),
    tertiary = Color(0xFF7D5260),
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31101D),
    safeContainer = Color(0xFFBFEFE0),
)

val DarkPalette = Palette(
    bg = Color(0xFF121318),
    surface = Color(0xFF1E1F26),
    text = Color(0xFFE3E2E9),
    dim = Color(0xFFC4C6D0),
    accent = Color(0xFFB6C4FF),
    onAccent = Color(0xFF1D2D61),
    alert = Color(0xFFFFB4AB),
    safe = Color(0xFF8FE0CB),
    warn = Color(0xFFE9C16C),
    rule = Color(0xFF44464F),
    high = Color(0xFF282A33),
    highest = Color(0xFF33343E),
    primaryContainer = Color(0xFF334478),
    onPrimaryContainer = Color(0xFFDCE1FF),
    secondaryContainer = Color(0xFF404659),
    onSecondaryContainer = Color(0xFFDCE2F9),
    tertiary = Color(0xFFEFB8C8),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    safeContainer = Color(0xFF1D4E45),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** Sans-serif throughout, following the Material 3 type scale. */
object Ty {
    val title = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 36.sp)
    val heading = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp)
    val rowTitle = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 15.sp, lineHeight = 22.sp)
    val bodyStrong = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp)
    val label = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp)
    val caption = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
fun UdyTheme(content: @Composable () -> Unit) {
    val dark = when (com.udyneos.browserm.Engine.prefs.theme) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.primaryContainer, onPrimaryContainer = p.onPrimaryContainer,
            secondaryContainer = p.secondaryContainer, onSecondaryContainer = p.onSecondaryContainer,
            tertiary = p.tertiary, tertiaryContainer = p.tertiaryContainer, onTertiaryContainer = p.onTertiaryContainer,
            background = p.bg, onBackground = p.text, surface = p.bg, onSurface = p.text, onSurfaceVariant = p.dim,
            outlineVariant = p.rule, error = p.alert,
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.primaryContainer, onPrimaryContainer = p.onPrimaryContainer,
            secondaryContainer = p.secondaryContainer, onSecondaryContainer = p.onSecondaryContainer,
            tertiary = p.tertiary, tertiaryContainer = p.tertiaryContainer, onTertiaryContainer = p.onTertiaryContainer,
            background = p.bg, onBackground = p.text, surface = p.bg, onSurface = p.text, onSurfaceVariant = p.dim,
            outlineVariant = p.rule, error = p.alert,
        )
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
