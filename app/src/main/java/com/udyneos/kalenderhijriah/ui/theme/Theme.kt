package com.udyneos.kalenderhijriah.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class Palette(val label: String, val light: Color, val dark: Color) {
    ZAMRUD("Zamrud", Color(0xFF0F5C4D), Color(0xFF7FD8C2)),
    LAUT("Laut Malam", Color(0xFF1E4E8C), Color(0xFFA9C8FF)),
    KURMA("Kurma", Color(0xFF7A4A1D), Color(0xFFF2BC85)),
}

private val base = Typography()
private val type = base.copy(
    displayMedium = base.displayMedium.copy(fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 48.sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

@Composable
fun HijriTheme(mode: String, palette: Palette, dynamic: Boolean, content: @Composable () -> Unit) {
    val dark = when (mode) { "dark" -> true; "light" -> false; else -> isSystemInDarkTheme() }
    val context = LocalContext.current
    val colors = when {
        dynamic && Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = palette.dark, onPrimary = Color(0xFF04201A),
            primaryContainer = palette.light, onPrimaryContainer = Color.White,
            secondaryContainer = Color(0xFF2B3B37), onSecondaryContainer = Color(0xFFE2F1EC),
            background = Color(0xFF0E1312), surface = Color(0xFF0E1312),
            surfaceVariant = Color(0xFF1C2523), onSurfaceVariant = Color(0xFFC3CFCB),
        )
        else -> lightColorScheme(
            primary = palette.light, onPrimary = Color.White,
            primaryContainer = palette.light, onPrimaryContainer = Color.White,
            secondaryContainer = Color(0xFFF4E3B2), onSecondaryContainer = Color(0xFF2B2205),
            background = Color(0xFFFAF8F3), surface = Color(0xFFFAF8F3),
            surfaceVariant = Color(0xFFEFEBE1), onSurfaceVariant = Color(0xFF45483F),
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = type,
        shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp)),
        content = content,
    )
}
