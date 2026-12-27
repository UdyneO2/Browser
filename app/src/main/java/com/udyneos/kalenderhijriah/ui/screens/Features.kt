package com.udyneos.kalenderhijriah.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeatureListCard(
    name: String,
    features: List<Feature>,
    expanded: Boolean,
    modifier: Modifier,
    pinned: Set<String>,
    onToggle: () -> Unit,
    onFeature: (Feature) -> Unit,
) {
    val turn by animateFloatAsState(if (expanded) 180f else 0f, Motion.micro(), label = "chevron")
    NaturalCard(modifier.animateContentSize(Motion.main())) {
        Row(
            Modifier.fillMaxWidth().pressScale().clickable(onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IconBadge(CATEGORY_ICONS[name] ?: AppIcons.Grid)
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.labelLarge)
                Text(
                    "${features.count { it.tab != null }} dari ${features.size} siap dipakai",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(AppIcons.Down, null, Modifier.size(16.dp).graphicsLayer { rotationZ = turn })
        }
        if (expanded) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                features.forEach { f -> FeatureChip(f, f.id in pinned) { onFeature(f) } }
            }
            Text(
                "Tahan lama untuk menyematkan. Yang pudar belum tersedia.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FeatureChip(feature: Feature, pinned: Boolean, onClick: () -> Unit) {
    val actions = LocalFeatureActions.current
    val color = if (pinned) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    Text(
        feature.name,
        Modifier.pressScale().clip(MaterialTheme.shapes.small).background(color)
            .combinedClickable(onLongClickLabel = "Sematkan", onLongClick = { actions(feature.id) }, onClick = onClick)
            .alpha(if (feature.tab == null) 0.45f else 1f)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelMedium,
    )
}

private val LocalFeatureActions = staticCompositionLocalOf<(String) -> Unit> { {} }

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
    var query by rememberSaveable { mutableStateOf("") }
    var expanded by rememberSaveable { mutableStateOf("Kalender") }
    val pinned = ui.settings.pinned
    val words = query.trim()
    val choose: (Feature) -> Unit = { f ->
        val target = f.tab
        if (target == null) {
            android.widget.Toast.makeText(context, "${f.name} belum tersedia.", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            open(target)
        }
    }
    val togglePin: (String) -> Unit = { id ->
        viewModel.change { s -> s.copy(pinned = if (id in s.pinned) s.pinned - id else s.pinned + id) }
    }

    CompositionLocalProvider(LocalFeatureActions provides togglePin) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "title") {
                Column {
                    Text("Katalog Fitur Islami", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${all.size} fitur dalam ${CATEGORY_ICONS.size} kategori",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "search") { SearchField(query, { query = it }, "Cari fitur, misalnya zakat atau kiblat") }
            val favorites = all.filter { it.id in pinned }
            if (words.isEmpty() && favorites.isNotEmpty()) {
                item(key = "pinned") {
                    FeatureListCard("Disematkan", favorites, true, Modifier.animateItem(), pinned, {}, choose)
                }
            }
            var found = false
            CATEGORY_ICONS.keys.forEach { name ->
                val inside = all.filter { it.category == name && (words.isEmpty() || it.name.contains(words, true)) }
                    .sortedByDescending { it.tab != null }
                if (inside.isNotEmpty()) {
                    found = true
                    item(key = name) {
                        FeatureListCard(
                            name, inside, words.isNotEmpty() || expanded == name, Modifier.animateItem(), pinned,
                            { expanded = if (expanded == name) "" else name }, choose,
                        )
                    }
                }
            }
            if (!found) item { Text("Belum ketemu. Coba kata yang lebih pendek.") }
        }
    }
}
