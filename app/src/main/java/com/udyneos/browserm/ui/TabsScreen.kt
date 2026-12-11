package com.udyneos.browserm.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.udyneos.browserm.TabManager

/** Tab overview: two columns of page cards, actions in a bottom bar. */
@Composable
fun TabsScreen(tabs: TabManager, back: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(tabs.tabs.toList(), key = { it.id }) { t ->
                val current = t.id == tabs.currentId
                val edge = when {
                    current -> p.accent
                    t.isPrivate -> p.alert
                    else -> p.rule
                }
                Column(Modifier.animateItem().clickable { tabs.select(t.id); back() }) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(0.78f).clip(RoundedCornerShape(14.dp))
                            .background(p.surface).border(if (current) 2.dp else 1.dp, edge, RoundedCornerShape(14.dp)),
                    ) {
                        val thumb = t.thumb
                        if (thumb != null) {
                            Image(
                                bitmap = thumb.asImageBitmap(), contentDescription = null,
                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Monogram(hostOf(t.url).ifEmpty { "·" }, size = 56.dp, outlined = t.isPrivate)
                            }
                        }
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(6.dp).size(32.dp).clip(RoundedCornerShape(16.dp))
                                .background(p.bg.copy(alpha = 0.85f)).clickable(onClickLabel = "Tutup tab") { tabs.close(t.id) },
                            contentAlignment = Alignment.Center,
                        ) { Glyph(G.Close, p.text, size = 16.dp) }
                    }
                    Row(Modifier.padding(top = 6.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (t.isPrivate) Text("Privat · ", style = Ty.caption, color = p.alert)
                        Text(
                            t.title.ifBlank { if (t.url.isEmpty()) "Tab baru" else hostOf(t.url) },
                            style = Ty.label, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(p.surface).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextAction("Tab baru", { tabs.newTab(); back() })
            if (tabs.privateSupported) TextAction("Privat", { tabs.newTab(null, true); back() })
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text("${tabs.tabs.size} tab", style = Ty.label, color = p.dim)
            }
            TextAction("Selesai", back)
        }
    }
}
