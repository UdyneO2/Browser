package com.udyneos.kalenderhijriah.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Satu bahasa desain: kanvas 24, garis 1.75, ujung dan sudut membulat. */
private fun icon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach {
            addPath(
                pathData = addPathNodes(it),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

object AppIcons {
    val Home = icon("home", "M4 11 L12 4 L20 11", "M6 9.5 V20 H18 V9.5", "M10 20 V15 A2 2 0 0 1 14 15 V20")
    val Calendar = icon("calendar", "M6 5 H18 A2 2 0 0 1 20 7 V18 A2 2 0 0 1 18 20 H6 A2 2 0 0 1 4 18 V7 A2 2 0 0 1 6 5 Z", "M4 10 H20", "M8 3 V7", "M16 3 V7", "M8 14 H8.01", "M12 14 H12.01", "M16 14 H16.01")
    val Grid = icon("grid", "M4 4 H10 V10 H4 Z", "M14 4 H20 V10 H14 Z", "M4 14 H10 V20 H4 Z", "M17 14 V20", "M14 17 H20")
    val Settings = icon("settings", "M4 7 H11", "M17 7 H20", "M14 4 A3 3 0 1 0 14 10 A3 3 0 1 0 14 4", "M4 17 H7", "M13 17 H20", "M10 14 A3 3 0 1 0 10 20 A3 3 0 1 0 10 14")
    val Crescent = icon("crescent", "M14 3 A9 9 0 1 0 21 15 A7 7 0 0 1 14 3 Z")
    val Mosque = icon("mosque", "M3 20 H21", "M5 20 V13 H19 V20", "M7 13 C5 8 11 7 12 4 C13 7 19 8 17 13", "M10 20 V17 A2 2 0 0 1 14 17 V20")
    val Kiblat = icon("kiblat", "M12 3 A9 9 0 1 0 12 21 A9 9 0 1 0 12 3", "M15.5 8.5 L13.5 13.5 L8.5 15.5 L10.5 10.5 Z")
    val Book = icon("book", "M12 6 C10 4 6 4 3 5 V19 C6 18 10 18 12 20 C14 18 18 18 21 19 V5 C18 4 14 4 12 6 Z", "M12 6 V20")
    val Beads = icon("beads", "M12 3 A2 2 0 1 0 12 7 A2 2 0 1 0 12 3", "M6 7 A2 2 0 1 0 6 11 A2 2 0 1 0 6 7", "M18 7 A2 2 0 1 0 18 11 A2 2 0 1 0 18 7", "M8 14 A2 2 0 1 0 8 18 A2 2 0 1 0 8 14", "M16 14 A2 2 0 1 0 16 18 A2 2 0 1 0 16 14", "M12 17 V21")
    val Calculator = icon("calculator", "M7 3 H17 A2 2 0 0 1 19 5 V19 A2 2 0 0 1 17 21 H7 A2 2 0 0 1 5 19 V5 A2 2 0 0 1 7 3 Z", "M8 7 H16", "M8.5 12 H8.51", "M12 12 H12.01", "M15.5 12 H15.51", "M8.5 16.5 H8.51", "M12 16.5 H12.01", "M15.5 16.5 H15.51")
    val School = icon("school", "M2 9 L12 4 L22 9 L12 14 Z", "M6 11.5 V16 C9 19 15 19 18 16 V11.5", "M22 9 V15")
    val Chart = icon("chart", "M4 4 V20 H20", "M8 16 V12", "M12 16 V8", "M16 16 V10")
    val Search = icon("search", "M11 4 A7 7 0 1 0 11 18 A7 7 0 1 0 11 4", "M16 16 L20 20")
    val Pin = icon("pin", "M9 3 H15 L14 9 L17 13 H7 L10 9 Z", "M12 13 V21")
    val Back = icon("back", "M19 12 H5", "M11 6 L5 12 L11 18")
    val Next = icon("next", "M5 12 H19", "M13 6 L19 12 L13 18")
    val Plus = icon("plus", "M12 5 V19", "M5 12 H19")
    val Minus = icon("minus", "M5 12 H19")
    val Sync = icon("sync", "M19 8 A8 8 0 0 0 5 9", "M5 4 V9 H10", "M5 16 A8 8 0 0 0 19 15", "M19 20 V15 H14")
    val Location = icon("location", "M12 21 C8 16.5 5 13.5 5 10 A7 7 0 0 1 19 10 C19 13.5 16 16.5 12 21 Z", "M12 7.5 A2.5 2.5 0 1 0 12 12.5 A2.5 2.5 0 1 0 12 7.5")
    val Bell = icon("bell", "M6 17 V11 A6 6 0 0 1 18 11 V17", "M4 17 H20", "M10 20 H14")
    val Download = icon("download", "M12 4 V15", "M7 11 L12 16 L17 11", "M5 20 H19")
    val Check = icon("check", "M5 12.5 L10 17 L19 7")
}
