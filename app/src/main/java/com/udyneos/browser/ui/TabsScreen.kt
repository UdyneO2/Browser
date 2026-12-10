package com.udyneos.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.udyneos.browser.TabManager

@Composable
fun TabsScreen(tabs: TabManager, back: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        ScreenHeader("Tabs", back) {
            TextAction("New tab", { tabs.newTab(); back() })
            if (tabs.privateSupported) TextAction("New private", { tabs.newTab(null, true); back() })
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(tabs.tabs.toList(), key = { it.id }) { t ->
                val current = t.id == tabs.currentId
                Row(
                    Modifier.fillMaxWidth().height(68.dp).clickable { tabs.select(t.id); back() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(4.dp).fillMaxHeight(0.75f).background(if (current) p.accent else Color.Transparent))
                    Monogram(hostOf(t.url).ifEmpty { "·" }, Modifier.padding(start = 16.dp), outlined = t.isPrivate)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(t.title.ifBlank { if (t.url.isEmpty()) "New tab" else hostOf(t.url) }, style = Ty.rowTitle, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row {
                            if (t.isPrivate) Text("Private · ", style = Ty.caption, color = p.alert)
                            Text(hostOf(t.url).ifEmpty { "Empty" }, style = Ty.caption, color = p.dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    IconTap(G.Close, { tabs.close(t.id) }, "Close tab", tint = p.dim)
                }
            }
        }
    }
}
