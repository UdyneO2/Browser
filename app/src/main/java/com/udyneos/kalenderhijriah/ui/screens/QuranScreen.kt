package com.udyneos.kalenderhijriah.ui.screens

import android.content.Intent
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.udyneos.kalenderhijriah.App
import com.udyneos.kalenderhijriah.data.Ayah
import com.udyneos.kalenderhijriah.data.Surah
import com.udyneos.kalenderhijriah.ui.MainViewModel
import com.udyneos.kalenderhijriah.ui.UiState
import com.udyneos.kalenderhijriah.ui.icons.AppIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** "surah:ayat" menjadi pasangan angka. */
private fun position(text: String): Pair<Int, Int>? {
    val parts = text.split(':').mapNotNull { it.toIntOrNull() }
    return if (parts.size == 2) parts[0] to parts[1] else null
}

private suspend fun play(file: File, speed: Float): Unit = suspendCancellableCoroutine<Unit> { continuation ->
    val player = MediaPlayer()
    continuation.invokeOnCancellation { player.release() }
    try {
        player.setDataSource(file.path)
        player.setOnCompletionListener {
            it.release()
            if (continuation.isActive) continuation.resume(Unit)
        }
        player.setOnErrorListener { _, _, _ ->
            player.release()
            if (continuation.isActive) continuation.resumeWithException(IOException("Audio rusak"))
            true
        }
        player.prepare()
        player.playbackParams = player.playbackParams.setSpeed(speed)
        player.start()
    } catch (e: Exception) {
        player.release()
        if (continuation.isActive) continuation.resumeWithException(e)
    }
}

@Composable
fun QuranScreen(ui: UiState, viewModel: MainViewModel) {
    val content = (LocalContext.current.applicationContext as App).content
    var surahs by remember { mutableStateOf<List<Surah>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableIntStateOf(0) }
    var startAt by rememberSaveable { mutableIntStateOf(1) }
    var query by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(retry) {
        failed = false
        try {
            surahs = content.surahs()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
    }

    val current = surahs.firstOrNull { it.number == open }
    if (current != null) {
        BackHandler { open = 0 }
        SurahReader(current, startAt, ui, viewModel) { open = 0 }
        return
    }

    fun go(surah: Int, ayah: Int) {
        startAt = ayah
        open = surah
    }

    // "2:255" langsung menuju ayat; selain itu cari nama atau nomor surah.
    val jump = position(query.trim())?.takeIf { (s, a) -> surahs.any { it.number == s && a in 1..it.ayahCount } }
    val shown = surahs.filter { it.name.contains(query.trim(), true) || it.number.toString() == query.trim() }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "tasbih") { TasbihCard(ui, viewModel) }
        item(key = "search") {
            SearchField(query, { query = it }, "Nama surah atau 2:255")
        }
        if (surahs.isEmpty()) {
            item {
                if (failed) {
                    Column {
                        Text("Daftar surah belum bisa diambil. Butuh internet untuk pertama kali.")
                        PressButton({ retry++ }) { Text("Coba lagi") }
                    }
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
        jump?.let { (s, a) -> item { NaturalCard(onClick = { go(s, a) }) { Text("Buka surah $s ayat $a") } } }
        if (query.isBlank()) {
            position(ui.settings.lastRead)?.let { (s, a) ->
                item {
                    NaturalCard(onClick = { go(s, a) }) {
                        Text("Lanjutkan membaca", style = MaterialTheme.typography.titleSmall)
                        Text("${surahs.firstOrNull { it.number == s }?.name ?: "Surah $s"} ayat $a", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            items(ui.settings.bookmarks.mapNotNull(::position).sortedWith(compareBy({ it.first }, { it.second }))) { (s, a) ->
                NaturalCard(onClick = { go(s, a) }) { Text("Tersimpan: surah $s ayat $a") }
            }
        }
        items(shown, key = { it.number }) { surah ->
            NaturalCard(Modifier.animateItem(), onClick = { go(surah.number, 1) }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(32.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primaryContainer),
                        Alignment.Center,
                    ) { Text("${surah.number}", style = MaterialTheme.typography.labelMedium) }
                    Column(Modifier.weight(1f)) {
                        Text(surah.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${surah.ayahCount} ayat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(surah.arabic, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun SurahReader(surah: Surah, startAt: Int, ui: UiState, viewModel: MainViewModel, back: () -> Unit) {
    val context = LocalContext.current
    val content = (context.applicationContext as App).content
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    var ayahs by remember { mutableStateOf<List<Ayah>>(emptyList()) }
    var error by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    var playing by remember { mutableIntStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    val s = ui.settings

    LaunchedEffect(surah.number, retry) {
        error = ""
        try {
            ayahs = content.ayahs(surah.number)
            if (startAt > 1) list.scrollToItem(startAt - 1)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Surah ini belum tersimpan. Sambungkan internet lalu coba lagi."
        }
    }

    fun stop() {
        job?.cancel()
        playing = 0
    }

    fun recite(queue: List<Ayah>) {
        stop()
        error = ""
        job = scope.launch {
            try {
                for (ayah in queue) {
                    playing = ayah.number
                    play(content.audio(surah.number, ayah), speed)
                }
                playing = 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                playing = 0
                error = "Audio belum bisa diputar. Cek internet, ya."
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(back) { Icon(AppIcons.Back, "Kembali ke daftar surah") }
            Text(surah.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            PressTextButton({ speed = if (speed >= 1.5f) 0.75f else speed + 0.25f }) { Text("${speed}x") }
            PressTextButton({ if (playing == 0) recite(ayahs) else stop() }, enabled = ayahs.isNotEmpty()) {
                Text(if (playing == 0) "Putar surah" else "Berhenti")
            }
        }
        Slider(
            s.arabicSize.toFloat(),
            { size -> viewModel.change { it.copy(arabicSize = size.toInt()) } },
            Modifier.padding(horizontal = 24.dp),
            valueRange = 22f..48f,
        )
        if (error.isNotEmpty()) {
            Text(error, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
            if (ayahs.isEmpty()) PressButton({ retry++ }, Modifier.padding(horizontal = 16.dp)) { Text("Coba lagi") }
        }
        if (ayahs.isEmpty() && error.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())

        LazyColumn(state = list, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            itemsIndexed(ayahs, key = { _, a -> a.number }) { index, ayah ->
                val key = "${surah.number}:${ayah.number}"
                val header = if (index == 0 || ayahs[index - 1].juz != ayah.juz) "Juz ${ayah.juz} · " else ""
                Section(header + "Ayat ${ayah.number}" + if (ayah.sajda) " · Sajdah" else "") {
                    Text(
                        ayah.arabic,
                        Modifier.fillMaxWidth(),
                        fontSize = s.arabicSize.sp,
                        lineHeight = (s.arabicSize * 1.9f).sp,
                        textAlign = TextAlign.Right,
                        color = if (playing == ayah.number) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(ayah.latin, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Text(ayah.translation)
                    Row {
                        PressTextButton({ if (playing == ayah.number) stop() else recite(listOf(ayah)) }) {
                            Text(if (playing == ayah.number) "Stop" else "Putar")
                        }
                        PressTextButton({ viewModel.change { it.copy(lastRead = key) } }) {
                            Text(if (s.lastRead == key) "Ditandai" else "Sampai sini")
                        }
                        PressTextButton({
                            viewModel.change { it.copy(bookmarks = if (key in it.bookmarks) it.bookmarks - key else it.bookmarks + key) }
                        }) { Text(if (key in s.bookmarks) "Lepas" else "Simpan") }
                        PressTextButton({
                            val text = "${ayah.arabic}\n\n${ayah.translation}\n(QS. ${surah.name}: ${ayah.number})"
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                            context.startActivity(Intent.createChooser(send, "Bagikan ayat"))
                        }) { Text("Bagikan") }
                    }
                }
            }
        }
    }
}
