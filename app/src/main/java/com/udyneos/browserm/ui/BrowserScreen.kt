package com.udyneos.browserm.ui

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.udyneos.browserm.Downloads
import com.udyneos.browserm.Engine
import com.udyneos.browserm.PlayerActivity
import com.udyneos.browserm.Screen
import com.udyneos.browserm.Sec
import com.udyneos.browserm.Tab
import com.udyneos.browserm.TabManager

private enum class Sheet { Shield, Menu }

@Composable
fun BrowserScreen(tabs: TabManager, go: (Screen) -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val tab = tabs.current
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var finding by remember { mutableStateOf(false) }

    BackHandler(enabled = sheet != null) { sheet = null }
    BackHandler(enabled = finding && sheet == null) {
        finding = false
        tab?.web?.clearMatches()
    }
    LaunchedEffect(tabs.message) {
        tabs.message?.let {
            Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show()
            tabs.message = null
        }
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = tab?.id ?: -1,
                    transitionSpec = {
                        val from = tabs.tabs.indexOfFirst { it.id == initialState }
                        val to = tabs.tabs.indexOfFirst { it.id == targetState }
                        val dir = if (to >= from) 1 else -1
                        val ms = dur(220)
                        (slideInHorizontally(tween(ms)) { it * dir / 3 } + fadeIn(tween(ms))) togetherWith
                            (slideOutHorizontally(tween(ms)) { -it * dir / 3 } + fadeOut(tween(ms)))
                    },
                    label = "tab",
                ) { id ->
                    val t = tabs.tabs.firstOrNull { it.id == id }
                    Box(Modifier.fillMaxSize()) {
                        if (t != null) {
                            key(t.id) {
                                AndroidView(
                                    factory = {
                                        (t.web.parent as? ViewGroup)?.removeView(t.web)
                                        t.web
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            if (t.url.isEmpty()) NewTabPage(t, tabs)
                            if (t.loading && t.progress in 1..99) {
                                Box(Modifier.fillMaxWidth(t.progress / 100f).height(2.dp).background(p.alert))
                            }
                        }
                    }
                }
                val mediaTab = tab
                if (mediaTab != null && Engine.prefs.sniffMedia && mediaTab.media.isNotEmpty() && mediaTab.url.isNotEmpty()) {
                    val n = mediaTab.media.size
                    Row(
                        Modifier.align(Alignment.BottomEnd).padding(12.dp).shadow(8.dp, RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp)).background(p.accent)
                            .clickable {
                                if (n == 1) {
                                    tabs.requestDownload(mediaTab, mediaTab.media[0], mediaTab.web.settings.userAgentString, "", "", -1L)
                                } else {
                                    sheet = Sheet.Shield
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Glyph(G.Download, p.onAccent, size = 18.dp)
                        Text(if (n == 1) "Unduh media" else "Unduh media ($n)", style = Ty.label, color = p.onAccent, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            if (finding && tab != null) {
                FindBar(tab) {
                    finding = false
                    tab.web.clearMatches()
                }
            } else {
                AddressBar(tab, tabs, onShield = { sheet = Sheet.Shield }, onMenu = { sheet = Sheet.Menu }, onDownloads = { go(Screen.Downloads) }, onTabs = {
                    tab?.captureThumb()
                    go(Screen.Tabs)
                })
            }
        }

        when (sheet) {
            Sheet.Shield -> if (tab != null) ShieldSheet(tab, onClose = { sheet = null })
            Sheet.Menu -> MenuSheet(tabs, go, onClose = { sheet = null }, onFind = { finding = true })
            null -> {}
        }

        tabs.pendingDownload?.let { d ->
            AlertDialog(
                onDismissRequest = { tabs.pendingDownload = null },
                containerColor = p.surface,
                title = { Text("Unduh ${d.fileName}?", style = Ty.heading, color = p.text) },
                text = {
                    val size = if (d.size > 0) Downloads.formatBytes(d.size) + " · " else ""
                    Text(size + hostOf(d.url), style = Ty.body, color = p.dim)
                },
                confirmButton = { TextAction("Download", { tabs.confirmDownload() }) },
                dismissButton = { TextAction("Batal", { tabs.pendingDownload = null }, color = p.dim) },
            )
        }

        tabs.linkMenu?.let { l ->
            AlertDialog(
                onDismissRequest = { tabs.linkMenu = null },
                containerColor = p.surface,
                title = { UrlText(l.url, maxLines = 2) },
                text = {
                    Column {
                        TextAction("Buka di tab baru", { tabs.newTab(l.url); tabs.linkMenu = null })
                        if (tabs.privateSupported) TextAction("Buka di tab privat baru", { tabs.newTab(l.url, true); tabs.linkMenu = null })
                        TextAction("Salin tautan", {
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", l.url))
                            tabs.linkMenu = null
                        })
                        if (l.isImage) TextAction("Unduh gambar", {
                            tabs.pendingDownload = com.udyneos.browserm.PendingDownload(l.url, "", Engine.core.fileNameFromUrl(l.url, ""), -1, tab?.url ?: "")
                            tabs.linkMenu = null
                        })
                    }
                },
                confirmButton = { TextAction("Tutup", { tabs.linkMenu = null }, color = p.dim) },
            )
        }

        tabs.popup?.let { e ->
            Dialog(onDismissRequest = { tabs.popup = null }) {
                Box(Modifier.width(340.dp).height(480.dp).clip(RoundedCornerShape(16.dp)).background(p.surface)) {
                    AndroidView(
                        factory = { c ->
                            WebView(c).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                webViewClient = object : WebViewClient() {
                                    override fun shouldInterceptRequest(view: WebView, request: android.webkit.WebResourceRequest) =
                                        if (request.url.host == "appassets.androidplatform.net") Engine.extensions.loader.shouldInterceptRequest(request.url) else null

                                    override fun shouldOverrideUrlLoading(view: WebView, request: android.webkit.WebResourceRequest) =
                                        request.url.host != "appassets.androidplatform.net"
                                }
                                Engine.extensions.attachPopup(this, e)
                                loadUrl("https://appassets.androidplatform.net/ext/${e.id}/${e.popup?.trimStart('/')}")
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        tabs.customView?.let { v ->
            AndroidView(
                factory = {
                    (v.parent as? ViewGroup)?.removeView(v)
                    v
                },
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        }
    }
}

// ------------------------------------------------------------------ address bar

@Composable
private fun AddressBar(tab: Tab?, tabs: TabManager, onShield: () -> Unit, onMenu: () -> Unit, onTabs: () -> Unit, onDownloads: () -> Unit) {
    val p = LocalPalette.current
    var editing by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf(TextFieldValue("")) }
    var hadFocus by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(editing) {
        if (editing && tab != null) {
            text = TextFieldValue(tab.url, selection = TextRange(0, tab.url.length))
            focus.requestFocus()
        }
    }

    val rail = when (tab?.sec) {
        Sec.SECURE -> p.safe
        Sec.INSECURE, Sec.BROKEN -> p.alert
        else -> p.rule
    }

    val collapsed = tab?.barCollapsed == true && !editing && tab?.url?.isNotEmpty() == true
    val ctx = androidx.compose.ui.platform.LocalContext.current

    var dlActive by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            dlActive = withContext(Dispatchers.IO) { Engine.core.downloadList().count { it.status == "running" || it.status == "queued" } }
            delay(1000)
        }
    }

    val side by animateDpAsState(if (collapsed) 72.dp else 12.dp, udySpring(), label = "dock")
    val dock = RoundedCornerShape(28.dp)
    Column(
        Modifier.padding(horizontal = side, vertical = 8.dp)
            .swipeToSwitch { d -> tabs.switchBy(d) }
            .shadow(6.dp, dock, clip = false)
            .clip(dock).background(p.surface)
            .animateContentSize(udySpring()),
    ) {
        if (collapsed) {
            Row(Modifier.height(44.dp).fillMaxWidth().clickable { tab?.barCollapsed = false }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.padding(start = 14.dp).size(8.dp).clip(RoundedCornerShape(4.dp)).background(rail))
                Box(Modifier.weight(1f).padding(end = 14.dp), contentAlignment = Alignment.Center) {
                    Text(hostOf(tab!!.url).removePrefix("www."), style = Ty.label, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            Row(
                Modifier.padding(start = 10.dp, end = 10.dp, top = 10.dp).fillMaxWidth().height(48.dp)
                    .clip(RoundedCornerShape(24.dp)).background(p.high),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp).clickable(onClickLabel = "Perlindungan halaman", onClick = onShield), contentAlignment = Alignment.Center) {
                    Glyph(G.Lock, rail, size = 18.dp)
                }
                Box(Modifier.weight(1f)) {
                    if (editing && tab != null) {
                        BasicTextField(
                            value = text,
                            onValueChange = { text = it },
                            singleLine = true,
                            textStyle = Ty.body.copy(color = p.text),
                            cursorBrush = SolidColor(p.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                            keyboardActions = KeyboardActions(onGo = {
                                tab.navigate(text.text)
                                editing = false
                            }),
                            modifier = Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { s ->
                                if (s.isFocused) hadFocus = true else if (hadFocus) {
                                    hadFocus = false
                                    editing = false
                                }
                            },
                        )
                    } else {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { editing = true },
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (tab == null || tab.url.isEmpty()) {
                                Text("Cari atau ketik alamat", style = Ty.body, color = p.dim)
                            } else {
                                UrlText(tab.url)
                            }
                        }
                    }
                }
                val blockedHere = tab?.blocked?.size ?: 0
                if (blockedHere > 0 && !editing) {
                    Text(blockedHere.toString(), style = Ty.label, color = p.safe, modifier = Modifier.padding(horizontal = 6.dp))
                }
                if (tab != null && tab.url.isNotEmpty()) {
                    IconTap(if (tab.loading) G.Stop else G.Reload, { if (tab.loading) tab.web.stopLoading() else tab.web.reload() }, if (tab.loading) "Berhenti" else "Muat ulang", tint = p.dim)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            NavItem(G.Back, "Kembali", enabled = tab?.canGoBack == true, onClick = { tab?.web?.goBack() })
            NavItem(G.Forward, "Maju", enabled = tab?.canGoForward == true, onClick = { tab?.web?.goForward() })
            NavItem(G.Download, "Unduhan", badge = dlActive, onClick = onDownloads)
            NavItem(G.Tabs, "Tab", count = tabs.tabs.size, active = true, onClick = onTabs)
            NavItem(G.Tune, "Menu", onClick = onMenu)
        }
    }
}

@Composable
private fun RowScope.NavItem(
    g: G, label: String, onClick: () -> Unit,
    enabled: Boolean = true, badge: Int = 0, count: Int = -1, active: Boolean = false,
) {
    val p = LocalPalette.current
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(enabled = enabled, onClickLabel = label, onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.width(56.dp).height(30.dp).clip(RoundedCornerShape(15.dp)).background(if (active) p.primaryContainer else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            val tint = if (active) p.onPrimaryContainer else p.text
            Glyph(g, if (enabled) tint else tint.copy(alpha = 0.35f), size = 22.dp)
            if (count >= 0) Text(count.toString(), style = Ty.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = tint, modifier = Modifier.padding(top = 2.dp))
            if (badge > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(end = 8.dp).size(16.dp).clip(RoundedCornerShape(8.dp)).background(p.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (badge > 9) "9+" else badge.toString(), style = Ty.caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold), color = p.onTertiaryContainer)
                }
            }
        }
        Text(label, style = Ty.caption.copy(fontSize = 11.sp), color = if (enabled) (if (active) p.text else p.dim) else p.dim.copy(alpha = 0.4f), modifier = Modifier.padding(top = 2.dp))
    }
}

// ------------------------------------------------------------------ new tab

@Composable
private fun NewTabPage(tab: Tab, tabs: TabManager) {
    val p = LocalPalette.current
    val marks = Engine.store.bookmarks.take(8).map { it.url to it.title.ifBlank { hostOf(it.url) } }
    val tiles = marks.ifEmpty {
        listOf(
            "https://en.wikipedia.org/" to "Wikipedia",
            "https://www.openstreetmap.org/" to "OpenStreetMap",
            "https://developer.mozilla.org/" to "MDN",
            "https://github.com/" to "GitHub",
        )
    }
    val dnsName = when (Engine.prefs.dns) {
        "cloudflare" -> "Cloudflare DoH"
        "google" -> "Google DoH"
        "quad9" -> "Quad9 DoH"
        "custom" -> "DoH kustom"
        else -> "DNS sistem"
    }
    val card = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxSize().background(p.bg).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Halaman Awal", style = Ty.title, color = p.text)
                Text(dnsName, style = Ty.label, color = p.dim)
            }
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(p.secondaryContainer)
                    .clickable(onClickLabel = "Tab baru") { tabs.newTab() },
                contentAlignment = Alignment.Center,
            ) { Glyph(G.Plus, p.onSecondaryContainer) }
        }
        Column(Modifier.fillMaxWidth().clip(card).background(p.surface).padding(18.dp)) {
            Text(if (marks.isEmpty()) "Situs pilihan" else "Bookmark", style = Ty.heading, color = p.text)
            Spacer(Modifier.height(12.dp))
            tiles.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    row.forEach { (url, name) ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { tab.navigate(url) }.padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Monogram(hostOf(url), size = 48.dp)
                            Text(name, style = Ty.caption, color = p.dim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Column(Modifier.fillMaxWidth().clip(card).background(p.safeContainer).padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(G.Shield, p.safe, size = 28.dp)
                Column(Modifier.padding(start = 14.dp)) {
                    Text("${Engine.blockedTotal} pelacak diblokir", style = Ty.heading, color = p.text)
                    Text("$dnsName \u2022 sesi ini", style = Ty.caption, color = p.dim)
                }
            }
            if (Engine.recentBlocked.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Engine.recentBlocked.take(3).forEach { h ->
                    Text(h, style = Ty.caption, color = p.dim, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
        val recent = Engine.store.history.filter { it.url.startsWith("http") }.take(3)
        Column(Modifier.fillMaxWidth().clip(card).background(p.surface).padding(18.dp)) {
            Text("Terakhir dibuka", style = Ty.heading, color = p.text)
            if (recent.isEmpty()) {
                Text("Halaman yang Anda buka akan muncul di sini.", style = Ty.body, color = p.dim, modifier = Modifier.padding(top = 6.dp))
            } else {
                recent.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(16.dp)).clickable { tab.navigate(e.url) }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Monogram(hostOf(e.url), size = 36.dp)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(e.title.ifBlank { hostOf(e.url) }, style = Ty.rowTitle, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(hostOf(e.url), style = Ty.caption, color = p.dim, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

// ------------------------------------------------------------------ sheets

@Composable
private fun SheetFrame(onClose: () -> Unit, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    val shown = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visibleState = shown, enter = fadeIn(tween(dur(180)))) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
            )
        }
        AnimatedVisibility(
            visibleState = shown,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(udySpring()) { it },
        ) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(p.surface)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                    .navigationBarsPadding().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            ) { content() }
        }
    }
}

@Composable
private fun ShieldSheet(tab: Tab, onClose: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Engine.prefs.adblock) }
    SheetFrame(onClose) {
        Text(hostOf(tab.url).ifEmpty { "Belum ada halaman" }, style = Ty.title, color = p.text, modifier = Modifier.padding(horizontal = 20.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        val (msg, col) = when (tab.sec) {
            Sec.SECURE -> "Koneksi terenkripsi (HTTPS)" to p.safe
            Sec.INSECURE -> "Tidak terenkripsi. Orang lain di jaringan ini bisa membaca halaman ini." to p.alert
            Sec.BROKEN -> "Sertifikat situs tidak bisa diverifikasi." to p.alert
            Sec.NONE -> "Tidak ada yang perlu diperiksa di halaman ini." to p.dim
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(20.dp).background(col))
            Text(msg, style = Ty.body, color = col, modifier = Modifier.padding(start = 12.dp))
        }
        SettingRow("Blokir iklan dan pelacak", if (on) "Aktif untuk semua situs" else "Mati untuk semua situs") {
            UdySwitch(on) {
                on = it
                Engine.prefs.adblock = it
                Engine.core.adblockSetEnabled(it)
                tab.web.reload()
            }
        }
        val host = hostOf(tab.url)
        if (on && host.isNotEmpty()) {
            var siteOn by remember(host) { mutableStateOf(!Engine.prefs.isSiteAllowed(host)) }
            SettingRow("Blokir di situs ini", if (siteOn) "Pemblokiran aktif untuk $host" else "$host boleh menampilkan iklan dan pelacak") {
                UdySwitch(siteOn) {
                    siteOn = it
                    Engine.prefs.setSiteAllowed(host, !it)
                    tab.web.reload()
                }
            }
        }
        val counts = tab.blocked.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        Text("Dihentikan di halaman ini (${tab.blocked.size})", style = Ty.heading, color = p.text, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        if (counts.isEmpty()) {
            Hint("Tidak ada yang diblokir di sini.")
        } else {
            counts.take(8).forEach { (h, n) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Text(h, style = Ty.body, color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(n.toString(), style = Ty.body, color = p.dim)
                }
            }
        }
        if (tab.media.isNotEmpty()) {
            Text("Media di halaman ini (${tab.media.size})", style = Ty.heading, color = p.text, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
            tab.media.forEach { m ->
                Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(Engine.core.fileNameFromUrl(m, ""), style = Ty.bodyStrong, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(hostOf(m), style = Ty.caption, color = p.dim)
                    Row {
                        TextAction("Putar", {
                            ctx.startActivity(Intent(ctx, PlayerActivity::class.java).setData(Uri.parse(m)))
                            onClose()
                        })
                        TextAction("Download", {
                            try {
                                Downloads.start(ctx, m, Engine.core.fileNameFromUrl(m, ""), "", tab.url)
                                Toast.makeText(ctx, "Unduhan dimulai", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(ctx, e.message ?: "Unduhan tidak bisa dimulai", Toast.LENGTH_SHORT).show()
                            }
                            onClose()
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuSheet(tabs: TabManager, go: (Screen) -> Unit, onClose: () -> Unit, onFind: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val tab = tabs.current
    val marked = tab != null && Engine.store.isBookmarked(tab.url)
    @Composable
    fun Item(g: G, title: String, sub: String? = null, action: () -> Unit) {
        Row(
            Modifier.fillMaxWidth().clickable { onClose(); action() }.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph(g, p.text)
            Column(Modifier.padding(start = 16.dp)) {
                Text(title, style = Ty.body, color = p.text)
                if (sub != null) Text(sub, style = Ty.caption, color = p.dim)
            }
        }
    }
    SheetFrame(onClose) {
        Item(G.Plus, "Tab baru") { tabs.newTab() }
        if (tabs.privateSupported) Item(G.Mask, "Tab privat baru", "Cookie dan riwayat terpisah, dihapus saat ditutup") { tabs.newTab(null, true) }
        if (tab != null && tab.url.startsWith("http")) {
            Item(if (marked) G.StarFilled else G.Star, if (marked) "Hapus bookmark" else "Bookmark halaman ini") { Engine.store.toggleBookmark(tab.url, tab.title) }
            Item(G.Search, "Cari di halaman") { onFind() }
            Item(G.Share, "Bagikan tautan") {
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tab.url), null))
            }
        }
        val active = Engine.core.downloadList().count { it.status == "running" || it.status == "queued" }
        Item(G.Download, "Unduhan", if (active > 0) "$active berjalan" else null) { go(Screen.Downloads) }
        Item(G.Book, "Bookmark dan riwayat") { go(Screen.Library) }
        Item(G.Puzzle, "Ekstensi") { go(Screen.Extensions) }
        Engine.extensions.items.filter { it.enabled && it.popup != null }.forEach { e ->
            Item(G.Puzzle, e.name, "Buka popup ekstensi") { tabs.popup = e }
        }
        Item(G.Gear, "Pengaturan") { go(Screen.Settings) }
    }
}

@Composable
private fun FindBar(tab: Tab, onDone: () -> Unit) {
    val p = LocalPalette.current
    var q by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(p.surface)) {
        Row(Modifier.height(52.dp).fillMaxWidth().padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Text("Cari di halaman", style = Ty.body, color = p.dim)
                BasicTextField(
                    value = q,
                    onValueChange = {
                        q = it
                        tab.find(it)
                    },
                    singleLine = true,
                    textStyle = Ty.body.copy(color = p.text),
                    cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { tab.findNext(true) }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
            if (q.isNotEmpty()) {
                Text(if (tab.findCount == 0) "Tidak ada hasil" else "${tab.findIndex + 1} dari ${tab.findCount}", style = Ty.caption, color = p.dim)
            }
            IconTap(G.Up, { tab.findNext(false) }, "Hasil sebelumnya", enabled = tab.findCount > 0)
            IconTap(G.Down, { tab.findNext(true) }, "Hasil berikutnya", enabled = tab.findCount > 0)
            TextAction("Selesai", onDone)
        }
    }
}


/** Horizontal swipe on the bar moves to the neighbouring tab, as in Safari. */
private fun Modifier.swipeToSwitch(onSwitch: (Int) -> Unit): Modifier = composed {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(onSwitch)
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    var dx by remember { mutableFloatStateOf(0f) }
    this.graphicsLayer { translationX = dx * 0.4f }.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragEnd = {
                val d = dx
                if (d <= -threshold) latest(1) else if (d >= threshold) latest(-1)
                scope.launch { animate(d, 0f, animationSpec = udySpring()) { v, _ -> dx = v } }
            },
            onDragCancel = { scope.launch { animate(dx, 0f, animationSpec = udySpring()) { v, _ -> dx = v } } },
            onHorizontalDrag = { _, amount -> dx += amount },
        )
    }
}
