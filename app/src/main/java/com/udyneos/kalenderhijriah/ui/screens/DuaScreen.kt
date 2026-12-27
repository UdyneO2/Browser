package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.udyneos.kalenderhijriah.App
import com.udyneos.kalenderhijriah.data.DUA_CATEGORIES
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState

@Composable
fun DuaScreen(ui: UiState, viewModel: MainViewModel) {
    val content = (LocalContext.current.applicationContext as App).content
    val all = remember { DUA_CATEGORIES.keys.associateWith(content::duas) }
    var category by rememberSaveable { mutableStateOf("morning-dhikr") }
    var query by rememberSaveable { mutableStateOf("") }
    val favorites = ui.settings.favoriteDuas
    val shown = if (query.isBlank()) {
        all.getValue(category)
    } else {
        all.values.flatten().filter { it.title.contains(query.trim(), true) }
    }.sortedByDescending { it.id in favorites }

    Column {
        OutlinedTextField(
            query, { query = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Cari doa, misalnya tidur") },
            singleLine = true,
        )
        LazyRow(contentPadding = PaddingValues(16.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(DUA_CATEGORIES.entries.toList()) { (key, label) ->
                PressChip(category == key && query.isBlank(), { category = key; query = "" }, { Text(label) })
            }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (shown.isEmpty()) item { Text("Belum ketemu. Coba kata lain.") }
            items(shown, key = { it.id }) { dua ->
                Section(dua.title) {
                    Text(dua.arabic, Modifier.fillMaxWidth(), fontSize = 26.sp, lineHeight = 48.sp, textAlign = TextAlign.Right)
                    if (dua.latin.isNotBlank()) Text(dua.latin, color = MaterialTheme.colorScheme.primary)
                    Text(dua.translation)
                    if (dua.notes.isNotBlank()) Text(dua.notes, style = MaterialTheme.typography.bodySmall)
                    if (dua.source.isNotBlank()) Text("Sumber: ${dua.source}", style = MaterialTheme.typography.labelMedium)
                    PressTextButton({
                        viewModel.change {
                            it.copy(favoriteDuas = if (dua.id in it.favoriteDuas) it.favoriteDuas - dua.id else it.favoriteDuas + dua.id)
                        }
                    }) { Text(if (dua.id in favorites) "Hapus dari favorit" else "Jadikan favorit") }
                }
            }
        }
    }
}
