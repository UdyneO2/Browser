package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.App
import com.udyneos.kalenderhijriah.domain.*
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Sage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private fun decodeTune(text: String): Map<Prayer, Int> = text.split(';').mapNotNull { part ->
    val (name, value) = part.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
    val prayer = Prayer.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
    prayer to (value.toIntOrNull() ?: 0)
}.toMap()

private fun encodeTune(map: Map<Prayer, Int>) = map.entries.joinToString(";") { "${it.key.name}=${it.value}" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerScreen(ui: UiState, viewModel: MainViewModel, open: (Int) -> Unit) {
    val content = (LocalContext.current.applicationContext as App).content
    val s = ui.settings
    val city = cityNamed(s.city)
    var days by remember { mutableStateOf<List<PrayerDay>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(OffsetDateTime.now()) }
    val today = LocalDate.now()

    LaunchedEffect(Unit) {
        while (true) {
            now = OffsetDateTime.now()
            delay(1000)
        }
    }
    LaunchedEffect(city, s.method, today, retry) {
        failed = false
        days = emptyList()
        try {
            val method = METHODS[s.method] ?: 20
            val month = YearMonth.from(today)
            days = content.prayerMonth(month, city, method).filter { it.date >= today }.take(2)
            if (days.size < 2) days = days + content.prayerMonth(month.plusMonths(1), city, method).take(1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = days.isEmpty()
        }
    }

    val tune = decodeTune(s.tune)
    val tuned = days.map { it.tuned(tune) }
    val clock = DateTimeFormatter.ofPattern("HH:mm")

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val upcoming = nextPrayer(tuned, now)
        Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = Sage.HeroStart, contentColor = Color.White) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(AppIcons.Location, null, Modifier.size(16.dp))
                    Text(city.name, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Text(s.method, style = MaterialTheme.typography.labelSmall)
                }
                if (upcoming == null) {
                    Text("Menunggu jadwal", style = MaterialTheme.typography.titleMedium)
                } else {
                    val left = Duration.between(now.toInstant(), upcoming.second.toInstant())
                    Text("Menuju waktu ${upcoming.first.label}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "%02d:%02d:%02d".format(left.toHours(), left.toMinutes() % 60, left.seconds % 60),
                        style = MaterialTheme.typography.displayMedium,
                    )
                }
            }
        }

        val day = tuned.firstOrNull { it.date == today }
        if (day == null) {
            if (failed) {
                Text("Jadwal belum bisa diambil. Cek internet, ya.")
                PressButton({ retry++ }) { Text("Coba lagi") }
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        } else {
            Section("Jadwal sholat hari ini") {
                Prayer.entries.forEach { p ->
                    val active = upcoming?.first == p && upcoming.second.toLocalDate() == today
                    val accent = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.background)
                            .heightIn(min = 48.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(p.label, Modifier.weight(1f), color = accent, style = MaterialTheme.typography.labelLarge)
                        if (editing && p != Prayer.DHUHA) {
                            IconButton({ viewModel.change { it.copy(tune = encodeTune(tune + (p to (tune[p] ?: 0) - 1))) } }) {
                                Icon(AppIcons.Minus, "Kurangi satu menit")
                            }
                            Text("${tune[p] ?: 0}", color = accent)
                            IconButton({ viewModel.change { it.copy(tune = encodeTune(tune + (p to (tune[p] ?: 0) + 1))) } }) {
                                Icon(AppIcons.Plus, "Tambah satu menit")
                            }
                        }
                        Text(day.times.getValue(p).format(clock), color = accent, style = MaterialTheme.typography.titleSmall)
                        if (p.fardhu && !editing) {
                            val key = "$today:${p.name}"
                            Checkbox(key in s.prayed, { done ->
                                viewModel.change { it.copy(prayed = if (done) it.prayed + key else it.prayed - key) }
                            })
                        }
                    }
                }
                PressTextButton({ editing = !editing }) { Text(if (editing) "Selesai" else "Koreksi menit") }
            }
        }

        QiblaCard(ui)

        if (day != null) {
            tuned.getOrNull(1)?.let { next ->
                Section("Sepertiga malam terakhir") {
                    val start = lastThird(day.times.getValue(Prayer.MAGHRIB), next.times.getValue(Prayer.SUBUH))
                    Text("Mulai pukul ${start.format(clock)} nanti malam")
                }
            }
        }

        Section("Metode hisab") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                METHODS.keys.forEach { m -> PressChip(s.method == m, { viewModel.change { it.copy(method = m) } }, { Text(m) }) }
            }
        }
        Section("Kota") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CITIES.forEach { c -> PressChip(s.city == c.name, { viewModel.change { it.copy(city = c.name) } }, { Text(c.name) }) }
            }
        }
    }
}
