package com.udyneos.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.udyneos.browser.Engine
import com.udyneos.browser.TabManager

@Composable
fun ExtensionsScreen(tabs: TabManager, back: () -> Unit, install: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        ScreenHeader("Extensions", back) { TextAction("Install from file", install) }
        Hint("Experimental. Content scripts and part of the Chrome API work: storage, downloads, tabs and scripting. Extensions that need a background service worker, request blocking or other APIs will not work. Changes apply to tabs opened afterwards.")
        val list = Engine.extensions.items
        if (list.isEmpty()) {
            Text("No extensions installed. Choose a .zip or .crx file to add one.", style = Ty.body, color = p.dim, modifier = Modifier.padding(20.dp))
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(list.toList(), key = { it.id }) { e ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.name, style = Ty.rowTitle, color = p.text)
                            Text("Version ${e.version}", style = Ty.caption, color = p.dim)
                        }
                        UdySwitch(e.enabled) { Engine.extensions.setEnabled(e.id, it) }
                    }
                    if (e.description.isNotBlank()) Text(e.description, style = Ty.body, color = p.dim, maxLines = 3, modifier = Modifier.padding(top = 4.dp))
                    e.warnings.forEach { Text(it, style = Ty.caption, color = p.alert, modifier = Modifier.padding(top = 4.dp)) }
                    Row(Modifier.padding(top = 4.dp)) {
                        if (e.popup != null && e.enabled) TextAction("Open popup", { tabs.popup = e; back() })
                        TextAction("Remove", { Engine.extensions.remove(e.id) }, color = p.alert)
                    }
                }
            }
        }
    }
}
