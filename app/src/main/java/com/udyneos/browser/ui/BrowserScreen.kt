package com.udyneos.browser.ui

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
import com.udyneos.browser.Downloads
import com.udyneos.browser.Engine
import com.udyneos.browser.PlayerActivity
import com.udyneos.browser.Screen
import com.udyneos.browser.Sec
import com.udyneos.browser.Tab
import com.udyneos.browser.TabManager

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
                if (tab != null) {
                    key(tab.id) {
                        AndroidView(
                            factory = {
                                (tab.web.parent as? ViewGroup)?.removeView(tab.web)
                                tab.web
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (tab.url.isEmpty()) NewTabPage(tab)
                    if (tab.loading && tab.progress in 1..99) {
                        Box(Modifier.fillMaxWidth(tab.progress / 100f).height(2.dp).background(p.alert))
                    }
                }
            }
            if (finding && tab != null) {
                FindBar(tab) {
                    finding = false
                    tab.web.clearMatches()
                }
            } else {
                AddressBar(tab, tabs, onShield = { sheet = Sheet.Shield }, onMenu = { sheet = Sheet.Menu }, onTabs = {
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
                title = { Text("Download ${d.fileName}?", style = Ty.heading, color = p.text) },
                text = {
                    val size = if (d.size > 0) Downloads.formatBytes(d.size) + " · " else ""
                    Text(size + hostOf(d.url), style = Ty.body, color = p.dim)
                },
                confirmButton = { TextAction("Download", { tabs.confirmDownload() }) },
                dismissButton = { TextAction("Cancel", { tabs.pendingDownload = null }, color = p.dim) },
            )
        }

        tabs.linkMenu?.let { l ->
            AlertDialog(
                onDismissRequest = { tabs.linkMenu = null },
                containerColor = p.surface,
                title = { UrlText(l.url, maxLines = 2) },
                text = {
                    Column {
                        TextAction("Open in new tab", { tabs.newTab(l.url); tabs.linkMenu = null })
                        if (tabs.privateSupported) TextAction("Open in new private tab", { tabs.newTab(l.url, true); tabs.linkMenu = null })
                        TextAction("Copy link", {
                            (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", l.url))
                            tabs.linkMenu = null
                        })
                        if (l.isImage) TextAction("Download image", {
                            tabs.pendingDownload = com.udyneos.browser.PendingDownload(l.url, "", Engine.core.fileNameFromUrl(l.url, ""), -1, tab?.url ?: "")
                            tabs.linkMenu = null
                        })
                    }
                },
                confirmButton = { TextAction("Close", { tabs.linkMenu = null }, color = p.dim) },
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
private fun AddressBar(tab: Tab?, tabs: TabManager, onShield: () -> Unit, onMenu: () -> Unit, onTabs: () -> Unit) {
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

    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(p.surface).animateContentSize()) {
        if (collapsed) {
            Row(Modifier.height(40.dp).fillMaxWidth().clickable { tab?.barCollapsed = false }, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(rail))
                Box(Modifier.weight(1f).padding(end = 4.dp), contentAlignment = Alignment.Center) {
                    Text(hostOf(tab!!.url).removePrefix("www."), style = Ty.label, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
        Row(Modifier.height(52.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(rail))
            Box(Modifier.size(48.dp).clickable(onClickLabel = "Page protection", onClick = onShield), contentAlignment = Alignment.Center) {
                val n = tab?.blocked?.size ?: 0
                Glyph(G.Shield, if (n > 0) p.alert else p.dim)
                if (n > 0) Text(if (n > 99) "99" else n.toString(), style = Ty.caption.copy(fontSize = 10.sp), color = p.alert)
            }
            Box(Modifier.weight(1f).padding(end = 4.dp)) {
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
                            Text("Search or enter address", style = Ty.body, color = p.dim)
                        } else {
                            UrlText(tab.url)
                        }
                    }
                }
            }
            if (tab != null && tab.url.isNotEmpty()) {
                IconTap(if (tab.loading) G.Stop else G.Reload, { if (tab.loading) tab.web.stopLoading() else tab.web.reload() }, if (tab.loading) "Stop" else "Reload", tint = p.dim)
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
            IconTap(G.Back, { tab?.web?.goBack() }, "Back", enabled = tab?.canGoBack == true)
            IconTap(G.Forward, { tab?.web?.goForward() }, "Forward", enabled = tab?.canGoForward == true)
            IconTap(G.Share, {
                val u = tab?.url ?: ""
                if (u.startsWith("http")) {
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, u), null))
                }
            }, "Share", enabled = tab?.url?.startsWith("http") == true)
            IconTap(G.Menu, onMenu, "Menu")
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Tabs", onClick = onTabs), contentAlignment = Alignment.Center) {
                Glyph(G.Tabs, p.text)
                Text(tabs.tabs.size.toString(), style = Ty.caption.copy(fontSize = 11.sp), color = p.text, modifier = Modifier.padding(top = 2.dp))
            }
        }
        }
    }
}

// ------------------------------------------------------------------ new tab

@Composable
private fun NewTabPage(tab: Tab) {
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
    Column(Modifier.fillMaxSize().background(p.bg).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)) {
        Text("New tab", style = Ty.title, color = p.text)
        Text(if (marks.isEmpty()) "Start here, or type in the bar below." else "Your bookmarks", style = Ty.body, color = p.dim, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
        tiles.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                row.forEach { (url, name) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { tab.navigate(url) }.padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Monogram(hostOf(url), size = 44.dp)
                        Text(name, style = Ty.caption, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text("Stopped before loading", style = Ty.heading, color = p.text, modifier = Modifier.padding(top = 20.dp))
        if (Engine.recentBlocked.isEmpty()) {
            Text("Nothing yet. Hosts that ads and trackers use will be listed here.", style = Ty.body, color = p.dim, modifier = Modifier.padding(top = 4.dp))
        } else {
            Engine.recentBlocked.forEach { h ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(4.dp).height(18.dp).background(p.alert))
                    Text(h, style = Ty.body, color = p.text, modifier = Modifier.padding(start = 12.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ sheets

@Composable
private fun SheetFrame(onClose: () -> Unit, content: @Composable () -> Unit) {
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        )
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 560.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).background(p.surface)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .navigationBarsPadding().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
        ) { content() }
    }
}

@Composable
private fun ShieldSheet(tab: Tab, onClose: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Engine.prefs.adblock) }
    SheetFrame(onClose) {
        Text(hostOf(tab.url).ifEmpty { "No page loaded" }, style = Ty.title, color = p.text, modifier = Modifier.padding(horizontal = 20.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        val (msg, col) = when (tab.sec) {
            Sec.SECURE -> "Encrypted connection (HTTPS)" to p.safe
            Sec.INSECURE -> "Not encrypted. Others on this network can read this page." to p.alert
            Sec.BROKEN -> "The site's certificate could not be verified." to p.alert
            Sec.NONE -> "Nothing to check on this page." to p.dim
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(20.dp).background(col))
            Text(msg, style = Ty.body, color = col, modifier = Modifier.padding(start = 12.dp))
        }
        SettingRow("Block ads and trackers", if (on) "On for all sites" else "Off for all sites") {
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
            SettingRow("Block on this site", if (siteOn) "Blocking is on for $host" else "$host is allowed to show ads and trackers") {
                UdySwitch(siteOn) {
                    siteOn = it
                    Engine.prefs.setSiteAllowed(host, !it)
                    tab.web.reload()
                }
            }
        }
        val counts = tab.blocked.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }
        Text("Stopped on this page (${tab.blocked.size})", style = Ty.heading, color = p.text, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
        if (counts.isEmpty()) {
            Hint("Nothing was blocked here.")
        } else {
            counts.take(8).forEach { (h, n) ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)) {
                    Text(h, style = Ty.body, color = p.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(n.toString(), style = Ty.body, color = p.dim)
                }
            }
        }
        if (tab.media.isNotEmpty()) {
            Text("Media on this page (${tab.media.size})", style = Ty.heading, color = p.text, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp))
            tab.media.forEach { m ->
                Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(Engine.core.fileNameFromUrl(m, ""), style = Ty.bodyStrong, color = p.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(hostOf(m), style = Ty.caption, color = p.dim)
                    Row {
                        TextAction("Play", {
                            ctx.startActivity(Intent(ctx, PlayerActivity::class.java).setData(Uri.parse(m)))
                            onClose()
                        })
                        TextAction("Download", {
                            try {
                                Downloads.start(ctx, m, Engine.core.fileNameFromUrl(m, ""), "", tab.url)
                                Toast.makeText(ctx, "Download started", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(ctx, e.message ?: "Could not start the download", Toast.LENGTH_SHORT).show()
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
        Item(G.Plus, "New tab") { tabs.newTab() }
        if (tabs.privateSupported) Item(G.Mask, "New private tab", "Separate cookies and history, deleted when closed") { tabs.newTab(null, true) }
        if (tab != null && tab.url.startsWith("http")) {
            Item(if (marked) G.StarFilled else G.Star, if (marked) "Remove bookmark" else "Bookmark this page") { Engine.store.toggleBookmark(tab.url, tab.title) }
            Item(G.Search, "Find in page") { onFind() }
            Item(G.Share, "Share link") {
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tab.url), null))
            }
        }
        val active = Engine.core.downloadList().count { it.status == "running" || it.status == "queued" }
        Item(G.Download, "Downloads", if (active > 0) "$active in progress" else null) { go(Screen.Downloads) }
        Item(G.Book, "Bookmarks and history") { go(Screen.Library) }
        Item(G.Puzzle, "Extensions") { go(Screen.Extensions) }
        Engine.extensions.items.filter { it.enabled && it.popup != null }.forEach { e ->
            Item(G.Puzzle, e.name, "Open extension popup") { tabs.popup = e }
        }
        Item(G.Gear, "Settings") { go(Screen.Settings) }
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
                if (q.isEmpty()) Text("Find in page", style = Ty.body, color = p.dim)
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
                Text(if (tab.findCount == 0) "No results" else "${tab.findIndex + 1} of ${tab.findCount}", style = Ty.caption, color = p.dim)
            }
            IconTap(G.Up, { tab.findNext(false) }, "Previous result", enabled = tab.findCount > 0)
            IconTap(G.Down, { tab.findNext(true) }, "Next result", enabled = tab.findCount > 0)
            TextAction("Done", onDone)
        }
    }
}
