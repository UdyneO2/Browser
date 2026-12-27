package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import com.udyneos.kalenderhijriah.ui.theme.Motion
import com.udyneos.kalenderhijriah.ui.theme.pressScale
import org.json.JSONArray

private data class Feature(val id: String, val name: String, val category: String, val tab: Int?)

private val CATEGORY_ICONS = mapOf(
    "Kalender" to AppIcons.Calendar, "Sholat & Kiblat" to AppIcons.Mosque, "Al-Qur'an" to AppIcons.Book,
    "Dzikir & Doa" to AppIcons.Beads, "Fiqih & Zakat" to AppIcons.Calculator, "Belajar" to AppIcons.School,
    "Kebiasaan" to AppIcons.Chart, "Sistem" to AppIcons.Settings,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturesScreen(ui: UiState, viewModel: MainViewModel, open: (Int) -> Unit) {
    val context = LocalContext.current
    val all = remember {
        val array = JSONArray(context.assets.open("features.json").bufferedReader().use { it.readText() })
        (0 until array.length()).map {
            val o = array.getJSONObject(it)
            Feature(o.getString("id"), o.getString("name"), o.getString("category"), if (o.has("tab")) o.getInt("tab") else null)
        }
    }
    var search by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf("") }
    val pinned = ui.settings.pinned

    @Composable
    fun FeatureRow(f: Feature, modifier: Modifier) {
        ListItem(
            headlineContent = { Text(f.name) },
            supportingContent = { Text(if (f.tab != null) f.category else "${f.category} · segera hadir") },
            leadingContent = { Icon(CATEGORY_ICONS[f.category] ?: AppIcons.Grid, null) },
            trailingContent = {
                IconButton(
                    { viewModel.change { s -> s.copy(pinned = if (f.id in s.pinned) s.pinned - f.id else s.pinned + f.id) } },
                    Modifier.pressScale(),
                ) {
                    Icon(
                        AppIcons.Pin,
                        if (f.id in pinned) "Lepas pin" else "Pin",
                        tint = if (f.id in pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    )
                }
            },
            modifier = modifier.pressScale().clickable(enabled = f.tab != null) {
                search = false
                f.tab?.let(open)
            },
        )
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "search") {
            PressOutlinedButton({ search = true }, Modifier.fillMaxWidth().padding(16.dp)) {
                Icon(AppIcons.Search, null)
                Spacer(Modifier.width(8.dp))
                Text("Cari di ${all.size} fitur")
            }
        }
        items(all.filter { it.id in pinned }, key = { "pin-${it.id}" }) { FeatureRow(it, Modifier.animateItem()) }
        CATEGORY_ICONS.forEach { (name, icon) ->
            val inside = all.filter { it.category == name }.sortedByDescending { it.tab != null }
            item(key = name) {
                val turn by animateFloatAsState(if (expanded == name) 90f else 0f, Motion.micro(), label = "chevron")
                ListItem(
                    headlineContent = { Text(name, style = MaterialTheme.typography.titleMedium) },
                    supportingContent = { Text("${inside.count { it.tab != null }} dari ${inside.size} sudah bisa dipakai") },
                    leadingContent = { Icon(icon, null) },
                    trailingContent = { Icon(AppIcons.Next, null, Modifier.graphicsLayer { rotationZ = turn }) },
                    modifier = Modifier.animateItem().animateContentSize(Motion.main()).pressScale()
                        .clickable { expanded = if (expanded == name) "" else name },
                )
            }
            if (expanded == name) items(inside, key = { it.id }) { FeatureRow(it, Modifier.animateItem()) }
        }
    }

    if (search) {
        ModalBottomSheet(onDismissRequest = { search = false }) {
            val shown = all.filter { it.name.contains(query.trim(), ignoreCase = true) }
            Column(Modifier.fillMaxHeight(0.9f)) {
                OutlinedTextField(
                    query, { query = it },
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    placeholder = { Text("Ketik nama fitur") },
                    leadingIcon = { Icon(AppIcons.Search, null) },
                    singleLine = true,
                )
                LazyColumn(Modifier.animateContentSize(Motion.main())) {
                    if (shown.isEmpty()) item { Text("Belum ketemu. Coba kata yang lebih pendek.", Modifier.padding(16.dp)) }
                    items(shown, key = { it.id }) { FeatureRow(it, Modifier.animateItem()) }
                }
            }
        }
    }
}
