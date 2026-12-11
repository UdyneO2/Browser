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

/** Palette taken from a harbour chart: ink, paper, fathom blue, and the magenta used for navigation marks. */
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
)

val LightPalette = Palette(
    bg = Color(0xFFEDF1F0),
    surface = Color(0xFFF8FAF9),
    text = Color(0xFF0D1F2D),
    dim = Color(0xFF5F7280),
    accent = Color(0xFF1F5F7F),
    onAccent = Color(0xFFFFFFFF),
    alert = Color(0xFFB8286F),
    safe = Color(0xFF25805F),
    warn = Color(0xFF9A6A1F),
    rule = Color(0xFFCBD5D8),
)

val DarkPalette = Palette(
    bg = Color(0xFF0B1823),
    surface = Color(0xFF12283A),
    text = Color(0xFFE4ECEF),
    dim = Color(0xFF8FA3AF),
    accent = Color(0xFF6FB3D1),
    onAccent = Color(0xFF0B1823),
    alert = Color(0xFFE0529A),
    safe = Color(0xFF4FC49A),
    warn = Color(0xFFE0A84F),
    rule = Color(0xFF24394B),
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

/** Serif for titles (the voice of a chart legend), sans for working UI. */
object Ty {
    val title = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp)
    val heading = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp)
    val rowTitle = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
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
        darkColorScheme(primary = p.accent, onPrimary = p.onAccent, background = p.bg, surface = p.surface, onSurface = p.text)
    } else {
        lightColorScheme(primary = p.accent, onPrimary = p.onAccent, background = p.bg, surface = p.surface, onSurface = p.text)
    }
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
