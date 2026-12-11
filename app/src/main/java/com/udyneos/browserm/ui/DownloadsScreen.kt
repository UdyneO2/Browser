package com.udyneos.browserm.ui

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.udyneos.browserm.Downloads
import com.udyneos.browserm.Engine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import uniffi.udyneos_core.DownloadInfo
import java.io.File

/** One thin lane per parallel segment, each filled by its own real progress. */
@Composable
private fun Lanes(fractions: List<Float>, fill: Color, track: Color) {
    val n = fractions.size.coerceAtLeast(1)
    Canvas(Modifier.fillMaxWidth().height((n * 5 - 2).dp)) {
        val h = 3.dp.toPx()
        val gap = 2.dp.toPx()
        val list = if (fractions.isEmpty()) listOf(0f) else fractions
        list.forEachIndexed { i, f ->
            val y = i * (h + gap)
            drawRect(track, Offset(0f, y), Size(size.width, h))
            drawRect(fill, Offset(0f, y), Size(size.width * f.coerceIn(0f, 1f), h))
        }
    }
}

@Composable
fun DownloadsScreen(back: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(listOf<DownloadInfo>()) }
    var link by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            list = withContext(Dispatchers.IO) { Engine.core.downloadList().reversed() }
            delay(500)
        }
    }

    fun startLink() {
        val u = link.trim()
        if (u.isEmpty()) return
        try {
            Downloads.start(ctx, u, Engine.core.fileNameFromUrl(u, ""))
            link = ""
        } catch (e: Exception) {
            Toast.makeText(ctx, e.message ?: "Unduhan tidak bisa dimulai", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding()) {
        ScreenHeader("Unduhan", back)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(p.surface).padding(start = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (link.isEmpty()) Text("Tempel tautan untuk diunduh", style = Ty.body, color = p.dim)
                BasicTextField(
                    value = link,
                    onValueChange = { link = it },
                    singleLine = true,
                    textStyle = Ty.body.copy(color = p.text),
                    cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                    keyboardActions = KeyboardActions(onGo = { startLink() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            TextAction("Download", { startLink() }, enabled = link.isNotBlank())
        }
        if (list.isEmpty()) {
            Text(
                "Belum ada unduhan. Berkas yang Anda unduh dari halaman, dan media yang ditemukan di halaman, muncul di sini.",
                style = Ty.body, color = p.dim, modifier = Modifier.padding(20.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(list, key = { it.id }) { d -> DownloadItem(d) }
        }
    }
}

@Composable
private fun DownloadItem(d: DownloadInfo) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val done = d.downloadedBytes.toLong()
    val total = d.totalBytes.toLong()
    val fill = when (d.status) {
        "completed" -> p.safe
        "failed" -> p.alert
        "running" -> p.accent
        else -> p.dim
    }
    val status = when (d.status) {
        "running" -> buildString {
            append(Downloads.formatBytes(done))
            if (total > 0) append(" dari ").append(Downloads.formatBytes(total))
            append(" · ").append(Downloads.formatBytes(d.speedBps.toLong())).append("/s")
            append(if (d.resumable) " · ${d.segments} segmen" else " · satu koneksi")
        }
        "queued" -> "Menunggu slot kosong"
        "paused" -> "Dijeda · " + Downloads.formatBytes(done) + if (total > 0) " dari " + Downloads.formatBytes(total) else ""
        "completed" -> Downloads.formatBytes(total)
        "failed" -> d.error.ifBlank { "Gagal" }
        else -> "Dibatalkan"
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(File(d.destPath).name, style = Ty.bodyStrong, color = p.text, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(status, style = Ty.caption, color = if (d.status == "failed") p.alert else p.dim, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
        Lanes(d.segmentFractions, fill, p.rule)
        Row(Modifier.padding(top = 4.dp)) {
            when (d.status) {
                "running", "queued" -> {
                    TextAction("Jeda", { Engine.core.downloadPause(d.id) })
                    TextAction("Batal", { Engine.core.downloadCancel(d.id, true) }, color = p.alert)
                }
                "paused" -> {
                    TextAction("Lanjutkan", { Engine.core.downloadResume(d.id) })
                    TextAction("Batal", { Engine.core.downloadCancel(d.id, true) }, color = p.alert)
                }
                "failed" -> {
                    TextAction("Coba lagi", { Engine.core.downloadResume(d.id) })
                    TextAction("Hapus", { Engine.core.downloadCancel(d.id, true); Engine.core.downloadRemove(d.id) }, color = p.alert)
                }
                "completed" -> {
                    if (Downloads.isPlayable(d.destPath)) TextAction("Putar", { Downloads.play(ctx, d) }) else TextAction("Buka", { Downloads.open(ctx, d) })
                    TextAction("Bagikan", { Downloads.share(ctx, d) })
                    TextAction("Simpan ke Downloads", {
                        val ok = Downloads.saveToDownloads(ctx, d)
                        Toast.makeText(ctx, if (ok) "Disimpan ke Downloads/Browserm" else "Berkas tidak bisa disimpan", Toast.LENGTH_SHORT).show()
                    })
                    TextAction("Hapus", { File(d.destPath).delete(); Engine.core.downloadRemove(d.id) }, color = p.alert)
                }
                else -> TextAction("Hapus", { Engine.core.downloadRemove(d.id) }, color = p.alert)
            }
        }
    }
}
