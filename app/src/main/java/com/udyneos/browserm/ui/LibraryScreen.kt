package com.udyneos.browserm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.udyneos.browserm.Engine
import com.udyneos.browserm.Entry
import com.udyneos.browserm.TabManager

@Composable
fun LibraryScreen(tabs: TabManager, back: () -> Unit) {
    val p = LocalPalette.current
    var showHistory by remember { mutableStateOf(false) }
    val list = if (showHistory) Engine.store.history.toList() else Engine.store.bookmarks.toList()

    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        ScreenHeader("Pustaka", back) {
            if (showHistory && list.isNotEmpty()) TextAction("Hapus", { Engine.store.clearHistory() }, color = p.alert)
        }
        Row(Modifier.padding(horizontal = 12.dp)) {
            TextAction("Bookmark", { showHistory = false }, color = if (!showHistory) p.accent else p.dim)
            TextAction("Riwayat", { showHistory = true }, color = if (showHistory) p.accent else p.dim)
        }
        if (list.isEmpty()) {
            Text(
                if (showHistory) "Halaman yang Anda kunjungi tampil di sini. Tab privat tidak pernah dicatat." else "Halaman yang Anda bookmark tampil di sini. Pakai menu di halaman mana pun untuk menambahkan.",
                style = Ty.body, color = p.dim, modifier = Modifier.padding(20.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(list, key = { it.url + it.time }) { e ->
                Row(
                    Modifier.fillMaxWidth().clickable {
                        (tabs.current ?: tabs.newTab()).navigate(e.url)
                        back()
                    }.padding(start = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Monogram(hostOf(e.url))
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(e.title.ifBlank { hostOf(e.url) }, style = Ty.rowTitle, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        UrlText(e.url)
                        if (showHistory) Text(formatTime(e.time), style = Ty.caption, color = p.dim)
                    }
                    IconTap(G.Close, { remove(showHistory, e) }, "Hapus", tint = p.dim)
                }
            }
        }
    }
}

private fun remove(history: Boolean, e: Entry) {
    if (history) Engine.store.removeHistory(e) else Engine.store.removeBookmark(e)
}
