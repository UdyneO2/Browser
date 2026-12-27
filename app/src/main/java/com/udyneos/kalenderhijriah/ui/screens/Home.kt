package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.domain.Rules
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(ui: UiState, open: (Int) -> Unit) {
    val today = LocalDate.now()
    val offset = ui.settings.offset
    val date = ui.calculator.dual(today, offset)
    val events = remember(ui.calculator, offset, today) { ui.calculator.upcoming(today, offset) }
    val fasts = Rules.sunnahFasts(today, date.active)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { DualDateCard(date) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("Kiblat", AppIcons.Kiblat, Route.QIBLA),
                    Triple("Doa & dzikir", AppIcons.Book, Route.DUA),
                    Triple("Tasbih", AppIcons.Beads, Route.TASBIH),
                    Triple("Konverter", AppIcons.Calendar, Route.CONVERTER),
                    Triple("Zakat", AppIcons.Calculator, Route.ZAKAT),
                    Triple("Kebiasaan", AppIcons.Chart, Route.TRACKER),
                    Triple("Jurnal", AppIcons.Book, Route.JOURNAL),
                    Triple("Haji & umrah", AppIcons.Check, Route.CHECKLIST),
                    Triple("Masjid terdekat", AppIcons.Location, Route.MOSQUE),
                    Triple("Pengaturan", AppIcons.Settings, Route.SETTINGS),
                ).forEach { (label, icon, route) ->
                    PressTonalButton({ open(route) }) {
                        Icon(icon, null)
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        }
        item {
            Section("Bulan malam ini") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MoonPhase(date.active.day)
                    Text(moonName(date.active.day) + " (perkiraan dari tanggal Hijriah)")
                }
            }
        }
        item {
            Section("Puasa sunnah hari ini") {
                Text(if (fasts.isEmpty()) "Tidak ada anjuran khusus hari ini." else fasts.joinToString("\n"))
            }
        }
        item { Text("Menuju hari besar", style = MaterialTheme.typography.titleLarge) }
        items(events, key = { it.first.name }) { (event, day) ->
            val left = ChronoUnit.DAYS.between(today, day)
            Section(event.name, Modifier.animateItem()) {
                Text(day.indonesian())
                Text(
                    if (left == 0L) "Hari ini" else "$left hari lagi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun moonName(day: Int) = when (day) {
    in 1..3 -> "Hilal muda"
    in 4..6 -> "Sabit awal"
    in 7..9 -> "Separuh awal"
    in 10..12 -> "Cembung awal"
    in 13..16 -> "Purnama"
    in 17..20 -> "Cembung akhir"
    in 21..23 -> "Separuh akhir"
    else -> "Sabit akhir"
}

/** Bulan digambar per baris: batas terang-gelap berbentuk elips. */
@Composable
private fun MoonPhase(day: Int) {
    val lit = MaterialTheme.colorScheme.primary
    val shade = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(56.dp)) {
        val r = size.minDimension / 2
        drawCircle(shade)
        val phase = ((day - 1) / 29.5).coerceIn(0.0, 1.0)
        val k = cos(2 * PI * phase).toFloat()
        val waxing = phase <= 0.5
        var y = -r
        while (y < r) {
            val half = kotlin.math.sqrt(abs(r * r - y * y))
            val from = if (waxing) k * half else -half
            val to = if (waxing) half else -k * half
            if (to > from) drawRect(lit, Offset(r + from, r + y), Size(to - from, 1.5f))
            y += 1f
        }
    }
}
