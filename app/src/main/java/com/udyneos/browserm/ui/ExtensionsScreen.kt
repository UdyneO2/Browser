package com.udyneos.browserm.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.udyneos.browserm.Assessment
import com.udyneos.browserm.Catalog
import com.udyneos.browserm.CatalogItem
import com.udyneos.browserm.Engine
import com.udyneos.browserm.Support
import com.udyneos.browserm.TabManager
import com.udyneos.browserm.supportLabel

@Composable
private fun supportColor(s: Support): Color {
    val p = LocalPalette.current
    return when (s) {
        Support.FULL -> p.safe
        Support.PARTIAL -> p.warn
        Support.NONE -> p.alert
    }
}

/** Status line with a coloured rail, then one line per reason. */
@Composable
private fun SupportBlock(a: Assessment) {
    val p = LocalPalette.current
    val c = supportColor(a.support)
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.width(4.dp).height(if (a.reasons.isEmpty()) 20.dp else (20 + a.reasons.size * 17).dp).background(c))
        Column(Modifier.padding(start = 12.dp)) {
            Text(supportLabel(a.support), style = Ty.bodyStrong, color = c)
            a.reasons.forEach { Text(it, style = Ty.caption, color = p.dim) }
        }
    }
}

@Composable
fun ExtensionsScreen(tabs: TabManager, back: () -> Unit, install: () -> Unit) {
    val p = LocalPalette.current
    var url by remember { mutableStateOf(Engine.prefs.catalogUrl) }
    var catalog by remember { mutableStateOf<List<CatalogItem>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val ui = remember { Handler(Looper.getMainLooper()) }

    fun load() {
        Engine.prefs.catalogUrl = url.trim()
        loading = true
        error = null
        Thread {
            val r = Catalog.fetch(url.trim())
            ui.post {
                loading = false
                r.onSuccess { catalog = it }.onFailure { error = it.message ?: "Daftar tidak bisa dimuat" }
            }
        }.start()
    }

    fun installItem(item: CatalogItem) {
        busyId = item.id
        error = null
        Thread {
            val r = Catalog.install(item)
            ui.post {
                busyId = null
                r.onSuccess { tabs.message = "${it.name} terpasang" }.onFailure { error = "Pemasangan gagal: " + (it.message ?: "berkas tidak valid") }
            }
        }.start()
    }

    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        ScreenHeader("Ekstensi", back) { TextAction("Pasang dari berkas", install) }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Hint("Masih eksperimen. Content script dan sebagian API Chrome berjalan: storage, downloads, tabs, dan scripting. Perubahan berlaku untuk tab yang dibuka setelahnya.")
            }
            item { SectionTitle("Terpasang") }
            if (Engine.extensions.items.isEmpty()) {
                item { Text("Belum ada yang terpasang.", style = Ty.body, color = p.dim, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
            }
            items(Engine.extensions.items.toList(), key = { it.id }) { e ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name, style = Ty.rowTitle, color = p.text)
                            Text("Versi ${e.version}", style = Ty.caption, color = p.dim)
                        }
                        UdySwitch(e.enabled) { Engine.extensions.setEnabled(e.id, it) }
                    }
                    if (e.description.isNotBlank()) Text(e.description, style = Ty.body, color = p.dim, maxLines = 3, modifier = Modifier.padding(top = 4.dp))
                    SupportBlock(Assessment(e.support, e.reasons))
                    Row(Modifier.padding(top = 4.dp)) {
                        if (e.popup != null && e.enabled) TextAction("Buka popup", { tabs.popup = e; back() })
                        TextAction("Hapus", { Engine.extensions.remove(e.id) }, color = p.alert)
                    }
                }
            }

            item { SectionTitle("Tersedia") }
            item { Field("Alamat daftar (https)", url, { url = it }, placeholder = "https://example.com/extensions.json") }
            item {
                Row(Modifier.padding(horizontal = 12.dp)) {
                    TextAction(if (loading) "Memuat…" else "Muat daftar", { load() }, enabled = !loading && url.startsWith("https://"))
                }
            }
            error?.let { msg -> item { Text(msg, style = Ty.caption, color = p.alert, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) } }
            val list = catalog
            if (list != null && list.isEmpty()) {
                item { Text("Daftar kosong.", style = Ty.body, color = p.dim, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
            }
            items(list ?: emptyList(), key = { it.id }) { c ->
                val have = Engine.extensions.items.any { it.name == c.name }
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text(c.name, style = Ty.rowTitle, color = p.text)
                    if (c.version.isNotBlank()) Text("Versi ${c.version}", style = Ty.caption, color = p.dim)
                    if (c.description.isNotBlank()) Text(c.description, style = Ty.body, color = p.dim, maxLines = 3, modifier = Modifier.padding(top = 4.dp))
                    SupportBlock(c.assessment)
                    Row(Modifier.padding(top = 4.dp)) {
                        when {
                            busyId == c.id -> Text("Memasang…", style = Ty.label, color = p.dim, modifier = Modifier.padding(10.dp))
                            have -> Text("Terpasang", style = Ty.label, color = p.dim, modifier = Modifier.padding(10.dp))
                            c.assessment.support == Support.NONE -> TextAction("Pasang saja", { installItem(c) }, color = p.dim, enabled = busyId == null)
                            else -> TextAction("Pasang", { installItem(c) }, enabled = busyId == null)
                        }
                    }
                }
            }
            item { Box(Modifier.height(32.dp)) }
        }
    }
}
