package com.udyneos.kalenderhijriah.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.domain.*
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private fun rupiah(value: Long) = "Rp" + NumberFormat.getIntegerInstance(Locale("id", "ID")).format(value)

@Composable
private fun NumberField(value: String, label: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value,
        { onChange(it.filter(Char::isDigit).take(12)) },
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun Page(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConverterScreen(ui: UiState) {
    val offset = ui.settings.offset
    val today = LocalDate.now()
    val now = ui.calculator.dual(today, offset).active
    var day by rememberSaveable { mutableStateOf("${today.dayOfMonth}") }
    var month by rememberSaveable { mutableStateOf("${today.monthValue}") }
    var year by rememberSaveable { mutableStateOf("${today.year}") }
    var hDay by rememberSaveable { mutableStateOf("${now.day}") }
    var hMonth by rememberSaveable { mutableIntStateOf(now.month) }
    var hYear by rememberSaveable { mutableStateOf("${now.year}") }

    Page("Konverter tanggal") {
        Section("Masehi ke Hijriah") {
            NumberField(day, "Tanggal") { day = it }
            NumberField(month, "Bulan (1–12)") { month = it }
            NumberField(year, "Tahun") { year = it }
            val result = runCatching {
                val date = LocalDate.of(year.toInt(), month.toInt(), day.toInt())
                ui.calculator.dual(date, offset).active.toString()
            }.getOrDefault("Periksa lagi tanggalnya.")
            Text(result, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
        Section("Hijriah ke Masehi") {
            NumberField(hDay, "Tanggal") { hDay = it }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HIJRI_MONTHS.forEachIndexed { i, name -> PressChip(hMonth == i + 1, { hMonth = i + 1 }, { Text(name) }) }
            }
            NumberField(hYear, "Tahun Hijriah") { hYear = it }
            val d = hDay.toIntOrNull()
            val y = hYear.toIntOrNull()
            val result = if (d != null && y != null && d in 1..30) {
                ui.calculator.toGregorian(HijriDate(d, hMonth, y), offset)?.indonesian()
            } else {
                null
            }
            Text(result ?: "Tanggal itu tidak ada di kalender.", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZakatScreen(ui: UiState, viewModel: MainViewModel) {
    var kind by rememberSaveable { mutableStateOf("Mal") }
    var a by rememberSaveable { mutableStateOf("") }
    var b by rememberSaveable { mutableStateOf("") }
    var rain by rememberSaveable { mutableStateOf(false) }
    val gold = ui.settings.goldPrice
    val x = a.toLongOrNull() ?: 0
    val y = b.toLongOrNull() ?: 0

    Page("Zakat & fidyah") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Mal", "Penghasilan", "Perdagangan", "Perak", "Pertanian", "Fitrah", "Fidyah").forEach {
                PressChip(kind == it, { kind = it; a = ""; b = "" }, { Text(it) })
            }
        }
        if (kind in listOf("Mal", "Penghasilan", "Perdagangan")) {
            NumberField(if (gold == 0L) "" else "$gold", "Harga emas per gram hari ini (Rp)") { text ->
                viewModel.change { it.copy(goldPrice = text.toLongOrNull() ?: 0) }
            }
        }
        val result = when (kind) {
            "Mal" -> {
                NumberField(a, "Tabungan, emas, investasi yang sudah setahun (Rp)") { a = it }
                NumberField(b, "Utang jatuh tempo (Rp)") { b = it }
                rupiah(Zakat.wealth(x, y, gold))
            }
            "Perdagangan" -> {
                NumberField(a, "Modal berputar, stok, piutang lancar (Rp)") { a = it }
                NumberField(b, "Utang jatuh tempo (Rp)") { b = it }
                rupiah(Zakat.wealth(x, y, gold))
            }
            "Penghasilan" -> {
                NumberField(a, "Penghasilan sebulan (Rp)") { a = it }
                rupiah(Zakat.income(x, gold))
            }
            "Perak" -> {
                NumberField(a, "Berat perak (gram)") { a = it }
                NumberField(b, "Harga perak per gram (Rp)") { b = it }
                rupiah(Zakat.silver(x, y))
            }
            "Pertanian" -> {
                NumberField(a, "Hasil panen (kg gabah)") { a = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Diairi hujan atau sungai", Modifier.weight(1f))
                    Switch(rain, { rain = it })
                }
                "${Zakat.harvest(x, rain)} kg"
            }
            "Fitrah" -> {
                NumberField(a, "Jumlah jiwa") { a = it }
                "${Zakat.fitrahKg(x)} kg beras"
            }
            else -> {
                NumberField(a, "Jumlah hari") { a = it }
                NumberField(b, "Harga satu porsi makan (Rp)") { b = it }
                rupiah(x * y)
            }
        }
        Section(if (kind == "Fidyah") "Fidyah" else "Yang dikeluarkan") {
            Text(result, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
            Text("Nol berarti belum sampai nisab atau isian belum lengkap. Ini hitungan umum; pastikan ke amil atau ustadz.")
        }
    }
}

private val HABITS = listOf("Sholat berjamaah", "Sholat sunnah", "Tilawah", "Dzikir pagi petang", "Sedekah", "Puasa sunnah")

@Composable
fun TrackerScreen(ui: UiState, viewModel: MainViewModel) {
    val s = ui.settings
    val today = LocalDate.now()
    var amount by rememberSaveable { mutableStateOf("") }

    Page("Kebiasaan ibadah") {
        Section("Beruntun ${streak(s.habits, today)} hari") {
            HABITS.forEach { habit ->
                val key = "$today:$habit"
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(habit, Modifier.weight(1f))
                    Checkbox(key in s.habits, { on -> viewModel.change { it.copy(habits = if (on) it.habits + key else it.habits - key) } })
                }
            }
        }
        Section("14 hari terakhir") {
            (13L downTo 0L).forEach { back ->
                val day = today.minusDays(back)
                val done = HABITS.count { "$day:$it" in s.habits }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${day.dayOfMonth}/${day.monthValue}", Modifier.width(48.dp))
                    LinearProgressIndicator(progress = { done / HABITS.size.toFloat() }, modifier = Modifier.weight(1f).height(8.dp))
                }
            }
        }
        Section("Puasa yang belum diganti: ${s.qadha} hari") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PressTonalButton({ viewModel.change { it.copy(qadha = it.qadha + 1) } }) { Text("Tambah") }
                PressTonalButton({ viewModel.change { it.copy(qadha = (it.qadha - 1).coerceAtLeast(0)) } }, enabled = s.qadha > 0) {
                    Text("Sudah diganti")
                }
            }
        }
        Section("Total sedekah tercatat: ${rupiah(s.charity)}") {
            NumberField(amount, "Nominal (Rp)") { amount = it }
            PressButton({
                val value = amount.toLongOrNull() ?: 0
                viewModel.change { it.copy(charity = it.charity + value) }
                amount = ""
            }, enabled = amount.isNotEmpty()) { Text("Catat") }
        }
    }
}

private val CHECKLISTS = linkedMapOf(
    "Dokumen" to listOf("Paspor", "Visa", "Tiket", "Buku vaksin", "Salinan KTP dan KK", "Pas foto"),
    "Ibadah" to listOf("Kain ihram", "Mukena atau sarung", "Sajadah tipis", "Buku manasik", "Al-Qur'an saku"),
    "Kesehatan" to listOf("Obat pribadi", "Masker", "Tabir surya tanpa pewangi", "Sabun tanpa pewangi", "Botol minum"),
    "Pakaian" to listOf("Sandal nyaman", "Pakaian ganti", "Jaket tipis", "Tas pinggang"),
)

@Composable
fun ChecklistScreen(ui: UiState, viewModel: MainViewModel) {
    val done = ui.settings.checklist
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        item { Text("Perlengkapan haji & umrah", style = MaterialTheme.typography.headlineMedium) }
        CHECKLISTS.forEach { (group, entries) ->
            item(key = group) { Text(group, Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleLarge) }
            items(entries, key = { "$group/$it" }) { name ->
                Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f))
                    Checkbox(name in done, { on -> viewModel.change { it.copy(checklist = if (on) it.checklist + name else it.checklist - name) } })
                }
            }
        }
    }
}
