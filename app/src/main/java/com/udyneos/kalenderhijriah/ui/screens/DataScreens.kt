package com.udyneos.kalenderhijriah.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.data.Backup
import com.udyneos.kalenderhijriah.data.Settings
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import org.json.JSONObject
import java.time.LocalDate

@Composable
fun NoteEditor(settings: Settings, viewModel: MainViewModel, date: LocalDate) {
    val saved = remember(settings.notes, date) { JSONObject(settings.notes).optString(date.toString()) }
    var text by remember(date, saved) { mutableStateOf(saved) }
    OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Catatan atau hal yang disyukuri") }, minLines = 3)
    PressButton({
        viewModel.change {
            val notes = JSONObject(it.notes)
            if (text.isBlank()) notes.remove(date.toString()) else notes.put(date.toString(), text.trim())
            it.copy(notes = notes.toString())
        }
    }, enabled = text.trim() != saved) { Text("Simpan catatan") }
}

@Composable
fun JournalScreen(ui: UiState, viewModel: MainViewModel) {
    var date by remember { mutableStateOf(LocalDate.now()) }
    val notes = remember(ui.settings.notes) {
        val o = JSONObject(ui.settings.notes)
        o.keys().asSequence().map { it to o.getString(it) }.sortedByDescending { it.first }.toList()
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Jurnal harian", style = MaterialTheme.typography.headlineMedium) }
        item { Text(date.indonesian()) }
        item { Column { NoteEditor(ui.settings, viewModel, date) } }
        items(notes, key = { it.first }) { (day, text) ->
            ListItem(
                headlineContent = { Text(text) },
                supportingContent = { Text(LocalDate.parse(day).indonesian()) },
                modifier = Modifier.animateItem().clickable { date = LocalDate.parse(day) },
            )
        }
    }
}

@Composable
fun DataScreen(ui: UiState, viewModel: MainViewModel) {
    val context = LocalContext.current
    var message by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            message = runCatching {
                context.contentResolver.openOutputStream(uri, "wt")!!.bufferedWriter().use { it.write(Backup.export(ui.settings)) }
                "Cadangan tersimpan."
            }.getOrDefault("Gagal menyimpan cadangan.")
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            message = runCatching {
                val text = context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                Backup.restore(text, ui.settings)
                viewModel.change { Backup.restore(text, it) }
                "Data dipulihkan."
            }.getOrDefault("Berkas itu bukan cadangan Kalender Hijriah.")
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Section("Cadangan") {
            Text("Catatan, bookmark, dan kebiasaanmu disimpan ke satu berkas.")
            PressButton({ export.launch("kalender-hijriah.json") }) { Text("Simpan cadangan") }
            PressOutlinedButton({ import.launch(arrayOf("application/json", "application/octet-stream")) }) { Text("Pulihkan dari berkas") }
            if (message.isNotEmpty()) Text(message)
        }
        Section("Kunci PIN") {
            if (ui.settings.pinHash.isEmpty()) {
                PinField(pin, { pin = it }, "PIN 4–6 angka")
                PressButton({
                    val hash = hashPin(pin)
                    viewModel.change { it.copy(pinHash = hash) }
                    pin = ""
                }, enabled = pin.length >= 4) { Text("Aktifkan") }
                Text("Kalau lupa PIN, satu-satunya jalan adalah menghapus data aplikasi.")
            } else {
                Text("PIN aktif.")
                PressTextButton({ viewModel.change { it.copy(pinHash = "") } }) { Text("Matikan PIN") }
            }
        }
    }
}
