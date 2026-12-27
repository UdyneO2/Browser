package com.udyneos.kalenderhijriah.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Jalur diambil dari prototipe: kanvas 24, garis 1.75, ujung membulat. */
private fun icon(name: String, vararg paths: String, filled: Boolean = false): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEachIndexed { index, path ->
            addPath(
                pathData = addPathNodes(path),
                // Duotone hanya pada bentuk pertama (dan kotak-kotak grid).
                fill = if (filled && (index == 0 || name == "GridFilled")) SolidColor(Color.Black) else null,
                fillAlpha = 0.22f,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

object AppIcons {
    val Calendar = icon("Calendar", "M6 4 h12 a3 3 0 0 1 3 3 v12 a3 3 0 0 1 -3 3 h-12 a3 3 0 0 1 -3 -3 v-12 a3 3 0 0 1 3 -3 Z", "M16 2v4", "M8 2v4", "M3 10h18")
    val CalendarFilled = icon("CalendarFilled", "M6 4 h12 a3 3 0 0 1 3 3 v12 a3 3 0 0 1 -3 3 h-12 a3 3 0 0 1 -3 -3 v-12 a3 3 0 0 1 3 -3 Z", "M16 2v4", "M8 2v4", "M3 10h18", filled = true)
    val Clock = icon("Clock", "M3 12 a9 9 0 1 0 18 0 a9 9 0 1 0 -18 0 Z", "M12 7v5l3 2")
    val ClockFilled = icon("ClockFilled", "M3 12 a9 9 0 1 0 18 0 a9 9 0 1 0 -18 0 Z", "M12 7v5l3 2", filled = true)
    val Book = icon("Book", "M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1 0-5H20")
    val BookFilled = icon("BookFilled", "M4 19.5v-15A2.5 2.5 0 0 1 6.5 2H20v20H6.5a2.5 2.5 0 0 1 0-5H20", filled = true)
    val Grid = icon("Grid", "M5 3 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z", "M16 3 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z", "M16 14 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z", "M5 14 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z")
    val GridFilled = icon("GridFilled", "M5 3 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z", "M16 3 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z", "M16 14 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z", "M5 14 h3 a2 2 0 0 1 2 2 v3 a2 2 0 0 1 -2 2 h-3 a2 2 0 0 1 -2 -2 v-3 a2 2 0 0 1 2 -2 Z", filled = true)
    val Settings = icon("Settings", "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.604.852.997 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1Z", "M9 12 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0 Z")
    val SettingsFilled = icon("SettingsFilled", "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.604.852.997 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1Z", "M9 12 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0 Z", filled = true)
    val Crescent = icon("Crescent", "M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z")
    val Sync = icon("Sync", "M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8", "M3 3v5h5", "M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16", "M16 16h5v5")
    val Refresh = icon("Refresh", "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8", "M21 3v5h-5")
    val Restart = icon("Restart", "M3 12a9 9 0 1 0 3-6.7L3 8", "M3 3v5h5")
    val Download = icon("Download", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "M7 10l5 5 5-5", "M12 15V3")
    val Back = icon("Back", "M15 18l-6-6 6-6")
    val Next = icon("Next", "M9 18l6-6-6-6")
    val Down = icon("Down", "M6 9l6 6 6-6")
    val Location = icon("Location", "M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z", "M9 10 a3 3 0 1 0 6 0 a3 3 0 1 0 -6 0 Z")
    val Bell = icon("Bell", "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9", "M10.3 21a1.94 1.94 0 0 0 3.4 0")
    val Search = icon("Search", "M3 11 a8 8 0 1 0 16 0 a8 8 0 1 0 -16 0 Z", "M21 21l-4.3-4.3")
    val Kiblat = icon("Kiblat", "M12 2l7 19-7-4-7 4Z")
    val Check = icon("Check", "M20 6L9 17l-5-5")
    val Plus = icon("Plus", "M12 5v14", "M5 12h14")
    val Minus = icon("Minus", "M5 12h14")
    val Home = icon("Home", "M4 11l8-7 8 7", "M6 9.5V20h12V9.5")
    val Mosque = icon("Mosque", "M3 20h18", "M5 20v-7h14v7", "M7 13c-2-5 4-6 5-9 1 3 7 4 5 9", "M10 20v-3a2 2 0 0 1 4 0v3")
    val Beads = icon("Beads", "M10 5 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z", "M4 9 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z", "M16 9 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z", "M6 16 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z", "M14 16 a2 2 0 1 0 4 0 a2 2 0 1 0 -4 0 Z", "M12 17v4")
    val Calculator = icon("Calculator", "M7 3 h10 a2 2 0 0 1 2 2 v14 a2 2 0 0 1 -2 2 h-10 a2 2 0 0 1 -2 -2 v-14 a2 2 0 0 1 2 -2 Z", "M8 7h8", "M8.5 12h.01", "M12 12h.01", "M15.5 12h.01", "M8.5 16.5h.01", "M12 16.5h.01", "M15.5 16.5h.01")
    val School = icon("School", "M2 9l10-5 10 5-10 5Z", "M6 11.5V16c3 3 9 3 12 0v-4.5", "M22 9v6")
    val Chart = icon("Chart", "M4 4v16h16", "M8 16v-4", "M12 16V8", "M16 16v-6")
    val Pin = icon("Pin", "M9 3h6l-1 6 3 4H7l3-4Z", "M12 13v8")
}
