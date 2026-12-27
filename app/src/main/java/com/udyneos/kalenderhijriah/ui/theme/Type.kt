package com.udyneos.kalenderhijriah.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.udyneos.kalenderhijriah.R

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Semua gaya memakai angka tabular supaya jam dan tanggal tidak bergeser. */
private fun TextStyle.inter(weight: FontWeight? = null) =
    copy(fontFamily = InterFontFamily, fontFeatureSettings = "tnum", fontWeight = weight ?: fontWeight)

private val base = Typography()

val AppTypography = Typography(
    displayLarge = base.displayLarge.inter(FontWeight.Bold),
    displayMedium = base.displayMedium.inter(FontWeight.Bold).copy(fontSize = base.displaySmall.fontSize, lineHeight = base.displaySmall.lineHeight),
    displaySmall = base.displaySmall.inter(FontWeight.Bold),
    headlineLarge = base.headlineLarge.inter(FontWeight.Bold),
    headlineMedium = base.headlineMedium.inter(FontWeight.Bold).copy(fontSize = base.titleLarge.fontSize, lineHeight = base.titleLarge.lineHeight),
    headlineSmall = base.headlineSmall.inter(FontWeight.SemiBold),
    titleLarge = base.titleLarge.inter(FontWeight.SemiBold).copy(fontSize = base.bodyLarge.fontSize * 1.125f),
    titleMedium = base.titleMedium.inter(FontWeight.SemiBold),
    titleSmall = base.titleSmall.inter(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.inter(),
    bodyMedium = base.bodyMedium.inter(),
    bodySmall = base.bodySmall.inter(),
    labelLarge = base.labelLarge.inter(FontWeight.SemiBold),
    labelMedium = base.labelMedium.inter(),
    labelSmall = base.labelSmall.inter(),
)
