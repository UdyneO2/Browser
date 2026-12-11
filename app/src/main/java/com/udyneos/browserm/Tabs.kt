package com.udyneos.browserm

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.drawToBitmap
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.ByteArrayInputStream

enum class Sec { NONE, SECURE, INSECURE, BROKEN }

data class PendingDownload(val url: String, val userAgent: String, val fileName: String, val size: Long, val referer: String)
data class LinkTarget(val url: String, val isImage: Boolean)

private val main = Handler(Looper.getMainLooper())

class Tab(val id: Int, val isPrivate: Boolean, private val mgr: TabManager) {
    var title by mutableStateOf("")
    var url by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var sec by mutableStateOf(Sec.NONE)
    var loading by mutableStateOf(false)
    /** True while the person scrolls down: the address bar shrinks to the host name. */
    var barCollapsed by mutableStateOf(false)
    var thumb by mutableStateOf<Bitmap?>(null)
    var findCount by mutableIntStateOf(0)
    var findIndex by mutableIntStateOf(0)
    val blocked = mutableStateListOf<String>()
    val media = mutableStateListOf<String>()

    /** Restored tabs load their page only when first shown. */
    var lazyUrl: String? = null

    fun ensureLoaded() {
        val u = lazyUrl ?: return
        lazyUrl = null
        loadUrlChecked(u)
    }

    /** upgraded URL -> the http:// URL the person asked for, used to offer a fallback. */
    private val upgraded = HashMap<String, String>()

    @SuppressLint("SetJavaScriptEnabled")
    val web: WebView = WebView(mgr.activity).also { w ->
        if (isPrivate && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            WebViewCompat.setProfile(w, TabManager.PRIVATE_PROFILE)
        }
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.mediaPlaybackRequiresUserGesture = true
        s.setSupportZoom(true)
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.setSupportMultipleWindows(true)
        s.javaScriptCanOpenWindowsAutomatically = false
        s.safeBrowsingEnabled = true
        s.userAgentString = s.userAgentString.replace("; wv", "")
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, false)
        if (isPrivate) s.cacheMode = WebSettings.LOAD_NO_CACHE
        w.setBackgroundColor(0)
        w.setOnScrollChangeListener { _, _, y, _, oldY ->
            val dy = y - oldY
            if (y <= 0) barCollapsed = false else if (dy > 8) barCollapsed = true else if (dy < -8) barCollapsed = false
        }
        w.setFindListener { active, total, _ ->
            findIndex = active
            findCount = total
        }
        w.webViewClient = Client()
        w.webChromeClient = Chrome()
        w.setDownloadListener { u, ua, cd, mime, len ->
            mgr.requestDownload(this, u, ua, cd, mime, len)
        }
        w.setOnLongClickListener {
            val r = w.hitTestResult
            val extra = r.extra
            // Many sites put javascript: or # links on their own menus. Those get no menu from us,
            // so the page's own long-press and text selection keep working.
            val web = extra != null && (extra.startsWith("http://") || extra.startsWith("https://"))
            if (!web) return@setOnLongClickListener false
            when (r.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE, WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    mgr.linkMenu = LinkTarget(extra!!, r.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)
                    true
                }
                WebView.HitTestResult.IMAGE_TYPE -> {
                    mgr.linkMenu = LinkTarget(extra!!, true)
                    true
                }
                else -> false
            }
        }
        Engine.extensions.attach(w)
    }

    /** Small picture of the page for the tab overview. Needs the view to be on screen. */
    fun captureThumb() {
        if (url.isEmpty() || !web.isAttachedToWindow || web.width <= 0 || web.height <= 0) return
        try {
            val full = web.drawToBitmap()
            val w = 360
            val h = (w.toFloat() * full.height / full.width).toInt().coerceAtLeast(1)
            val small = Bitmap.createScaledBitmap(full, w, h, true)
            if (small !== full) full.recycle()
            thumb = small
        } catch (_: Throwable) {
        }
    }

    fun find(q: String) {
        if (q.isEmpty()) {
            web.clearMatches()
            findCount = 0
            findIndex = 0
        } else {
            web.findAllAsync(q)
        }
    }

    fun findNext(forward: Boolean) = web.findNext(forward)

    fun navigate(input: String) {
        val target = Engine.core.normalizeInput(input, Engine.prefs.searchTemplate)
        if (target.isBlank()) return
        loadUrlChecked(target)
    }

    private fun loadUrlChecked(target: String) {
        var u = target
        if (Engine.prefs.httpsOnly && u.startsWith("http://")) {
            val up = Engine.core.upgradeHttps(u)
            if (up != u) {
                upgraded[up] = u
                u = up
            }
        }
        url = u
        web.loadUrl(u)
    }

    fun destroy() {
        web.stopLoading()
        (web.parent as? android.view.ViewGroup)?.removeView(web)
        web.destroy()
    }

    // ------------------------------------------------------------------ clients

    private fun pageHost(): String = try {
        Uri.parse(url).host ?: ""
    } catch (_: Exception) {
        ""
    }

    private fun secFor(u: String) = when {
        u.startsWith("https://") -> Sec.SECURE
        u.startsWith("http://") -> Sec.INSECURE
        else -> Sec.NONE
    }

    private fun typeOf(r: WebResourceRequest): String {
        val path = r.url.path?.lowercase() ?: ""
        val accept = r.requestHeaders["Accept"] ?: ""
        return when {
            r.isForMainFrame -> "document"
            path.endsWith(".js") || path.endsWith(".mjs") -> "script"
            path.endsWith(".css") || accept.contains("text/css") -> "stylesheet"
            path.endsWith(".woff") || path.endsWith(".woff2") || path.endsWith(".ttf") -> "font"
            path.endsWith(".mp4") || path.endsWith(".webm") || path.endsWith(".m3u8") -> "media"
            accept.startsWith("image/") || path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".gif") || path.endsWith(".webp") || path.endsWith(".svg") -> "image"
            r.requestHeaders["X-Requested-With"] != null -> "xmlhttprequest"
            else -> "other"
        }
    }

    private fun errorPage(view: WebView, failing: String, title: String, message: String, actionLabel: String? = null, actionUrl: String? = null) {
        val dark = (mgr.activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val bg = if (dark) "#0B1823" else "#EDF1F0"
        val fg = if (dark) "#E4ECEF" else "#0D1F2D"
        val dim = if (dark) "#8FA3AF" else "#5F7280"
        val accent = if (dark) "#E0529A" else "#B8286F"
        val action = if (actionLabel != null && actionUrl != null)
            "<p><a href=\"${esc(actionUrl)}\">${esc(actionLabel)}</a></p>" else ""
        val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>body{margin:0;padding:28px 22px;background:$bg;color:$fg;font:16px/1.5 sans-serif}
h1{font:600 24px/1.25 serif;margin:0 0 12px;border-left:4px solid $accent;padding-left:12px}
p{margin:0 0 14px;max-width:34em}.u{color:$dim;word-break:break-all;font-size:14px}a{color:$accent;font-weight:600}</style></head>
<body><h1>${esc(title)}</h1><p>${esc(message)}</p><p class="u">${esc(failing)}</p>$action
<p><a href="${esc(failing)}">Try again</a></p></body></html>"""
        view.loadDataWithBaseURL(failing, html, "text/html", "utf-8", failing)
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val u = request.url.toString()
            return when (request.url.scheme) {
                "http" -> {
                    if (Engine.prefs.httpsOnly && request.isForMainFrame) {
                        val up = Engine.core.upgradeHttps(u)
                        if (up != u) {
                            upgraded[up] = u
                            view.loadUrl(up)
                            return true
                        }
                    }
                    false
                }
                "https", "about", "data", "blob" -> false
                "file", "content", "javascript" -> true
                else -> {
                    try {
                        mgr.activity.startActivity(Intent(Intent.ACTION_VIEW, request.url).addCategory(Intent.CATEGORY_BROWSABLE))
                    } catch (_: Exception) {
                    }
                    true
                }
            }
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val uri = request.url
            if (uri.host == "appassets.androidplatform.net") {
                return Engine.extensions.loader.shouldInterceptRequest(uri)
            }
            val u = uri.toString()
            if (!u.startsWith("http")) return null
            val host = uri.host ?: ""
            if (!request.isForMainFrame && !Engine.prefs.isSiteAllowed(pageHost()) && Engine.core.adblockShouldBlock(u, url, typeOf(request))) {
                main.post {
                    blocked.add(host)
                    Engine.noteBlocked(host)
                }
                return WebResourceResponse("text/plain", "utf-8", 204, "No Content", emptyMap(), ByteArrayInputStream(ByteArray(0)))
            }
            if (Engine.core.looksLikeMedia(u, "")) {
                main.post {
                    if (u !in media && media.size < 20) media.add(u)
                }
            }
            return null
        }

        override fun onPageStarted(view: WebView, u: String, favicon: Bitmap?) {
            url = u
            sec = secFor(u)
            loading = true
            blocked.clear()
            media.clear()
            canGoBack = view.canGoBack()
            canGoForward = view.canGoForward()
        }

        private fun injectCosmetic(view: WebView, u: String) {
            if (!u.startsWith("http")) return
            if (Engine.prefs.isSiteAllowed(Uri.parse(u).host ?: "")) return
            val css = Engine.core.adblockCosmeticCss(u)
            if (css.isBlank()) return
            view.evaluateJavascript(
                "(function(){var e=document.getElementById('__udy_css');if(!e){e=document.createElement('style');e.id='__udy_css';(document.head||document.documentElement).appendChild(e);}e.textContent=" +
                    JSONObject.quote(css) + ";})()",
                null,
            )
        }

        override fun onPageCommitVisible(view: WebView, u: String) = injectCosmetic(view, u)

        override fun onPageFinished(view: WebView, u: String) {
            loading = false
            canGoBack = view.canGoBack()
            canGoForward = view.canGoForward()
            injectCosmetic(view, u)
            val t = view.title ?: ""
            if (t.isNotBlank()) title = t
            if (!isPrivate) Engine.store.addHistory(u, title)
            mgr.saveSession()
        }

        override fun doUpdateVisitedHistory(view: WebView, u: String, isReload: Boolean) {
            url = u
            canGoBack = view.canGoBack()
            canGoForward = view.canGoForward()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (!request.isForMainFrame) return
            val failing = request.url.toString()
            val original = upgraded[failing]
            if (original != null) {
                errorPage(
                    view, failing, "Situs ini tidak mendukung koneksi aman",
                    "Browserm mencoba versi terenkripsi lebih dulu, tetapi tidak ada jawaban. Jika dibuka tanpa enkripsi, orang lain di jaringan bisa membaca dan mengubah isi halaman.",
                    "Buka tanpa enkripsi", original,
                )
                upgraded.remove(failing)
            } else {
                errorPage(view, failing, "Halaman tidak bisa dimuat", error.description?.toString() ?: "Koneksi gagal.")
            }
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
            sec = Sec.BROKEN
            errorPage(
                view, error.url ?: "", "Koneksi tidak privat",
                "Sertifikat situs tidak bisa diverifikasi, jadi Browserm berhenti memuatnya. Tidak ada data yang dikirim ke situs.",
            )
        }
    }

    inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress = newProgress
        }

        override fun onReceivedTitle(view: WebView, t: String?) {
            if (!t.isNullOrBlank()) title = t
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            mgr.showCustomView(view, callback)
        }

        override fun onHideCustomView() {
            mgr.hideCustomView()
        }

        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
            if (!isUserGesture) return false
            val t = mgr.newTab(null, isPrivate, true)
            (resultMsg.obj as WebView.WebViewTransport).webView = t.web
            resultMsg.sendToTarget()
            return true
        }

        override fun onShowFileChooser(view: WebView, cb: ValueCallback<Array<Uri>>, params: FileChooserParams): Boolean {
            return mgr.chooseFiles(cb, params)
        }

        override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
            request.deny()
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: android.webkit.GeolocationPermissions.Callback) {
            callback.invoke(origin, false, false)
        }
    }
}

class TabManager(val activity: ComponentActivity) : ExtHost {
    val tabs = mutableStateListOf<Tab>()
    var currentId by mutableIntStateOf(-1)
    var customView by mutableStateOf<View?>(null)
    var pendingDownload by mutableStateOf<PendingDownload?>(null)
    var linkMenu by mutableStateOf<LinkTarget?>(null)
    var popup by mutableStateOf<ExtInfo?>(null)
    var message by mutableStateOf<String?>(null)

    private var customCb: WebChromeClient.CustomViewCallback? = null
    private var nextId = 1
    private var fileCb: ValueCallback<Array<Uri>>? = null
    var launchChooser: ((Intent) -> Unit)? = null

    val privateSupported: Boolean = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    val current: Tab? get() = tabs.firstOrNull { it.id == currentId }

    init {
        Engine.extensions.host = this
        if (privateSupported) deletePrivateProfile()
    }

    fun newTab(url: String? = null, private: Boolean = false, select: Boolean = true, lazy: Boolean = false, title: String = ""): Tab {
        if (select) current?.captureThumb()
        val t = Tab(nextId++, private && privateSupported, this)
        tabs.add(t)
        if (!url.isNullOrBlank()) {
            if (lazy) {
                t.url = url
                t.title = title
                t.lazyUrl = url
            } else {
                t.navigate(url)
            }
        }
        if (select) setCurrent(t.id)
        saveSession()
        return t
    }

    private fun setCurrent(id: Int) {
        currentId = id
        current?.ensureLoaded()
    }

    /** Moves to the neighbouring tab. Returns false at either end of the list. */
    fun switchBy(delta: Int): Boolean {
        val i = tabs.indexOfFirst { it.id == currentId }
        val j = i + delta
        if (i < 0 || j !in tabs.indices) return false
        current?.captureThumb()
        select(tabs[j].id)
        return true
    }

    fun select(id: Int) {
        setCurrent(id)
        saveSession()
    }

    fun close(id: Int) {
        val i = tabs.indexOfFirst { it.id == id }
        if (i < 0) return
        val t = tabs.removeAt(i)
        t.destroy()
        if (currentId == id) setCurrent(tabs.getOrNull(minOf(i, tabs.size - 1))?.id ?: -1)
        if (tabs.none { it.isPrivate } && privateSupported) deletePrivateProfile()
        if (tabs.isEmpty()) newTab()
        saveSession()
    }

    // ------------------------------------------------------------------ session

    private val sessionFile = File(activity.filesDir, "session.json")

    /** Saves open normal tabs (never private ones) so they come back after a restart. */
    fun saveSession() {
        try {
            val saved = tabs.filter { !it.isPrivate && it.url.startsWith("http") }
            val arr = JSONArray()
            saved.forEach { arr.put(JSONObject().put("url", it.lazyUrl ?: it.url).put("title", it.title)) }
            val cur = saved.indexOfFirst { it.id == currentId }
            val tmp = File(sessionFile.path + ".tmp")
            tmp.writeText(JSONObject().put("current", cur).put("tabs", arr).toString())
            tmp.renameTo(sessionFile)
        } catch (_: Exception) {
        }
    }

    /** Returns true when at least one tab came back. */
    fun restore(): Boolean {
        return try {
            val o = JSONObject(sessionFile.readText())
            val arr = o.getJSONArray("tabs")
            if (arr.length() == 0) return false
            val cur = o.optInt("current", 0).coerceIn(0, arr.length() - 1)
            var curId = -1
            for (i in 0 until arr.length()) {
                val e = arr.getJSONObject(i)
                val t = newTab(e.getString("url"), false, false, true, e.optString("title"))
                if (i == cur) curId = t.id
            }
            setCurrent(curId)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun deletePrivateProfile() {
        try {
            ProfileStore.getInstance().deleteProfile(PRIVATE_PROFILE)
        } catch (_: Exception) {
        }
    }

    fun clearBrowsingData() {
        CookieManager.getInstance().removeAllCookies(null)
        android.webkit.WebStorage.getInstance().deleteAllData()
        Engine.store.clearHistory()
        tabs.forEach { it.web.clearCache(true) }
    }

    // ------------------------------------------------------------------ downloads

    fun requestDownload(tab: Tab, url: String, ua: String, cd: String, mime: String, len: Long) {
        if (!url.startsWith("http")) {
            message = "Jenis unduhan ini belum didukung"
            return
        }
        val name = Engine.core.fileNameFromUrl(url, cd)
        pendingDownload = PendingDownload(url, ua, name, len, tab.url)
    }

    fun confirmDownload() {
        val p = pendingDownload ?: return
        pendingDownload = null
        try {
            Downloads.start(activity, p.url, p.fileName, p.userAgent, p.referer)
            message = "Unduhan dimulai"
        } catch (e: Exception) {
            message = e.message ?: "Unduhan tidak bisa dimulai"
        }
    }

    // ------------------------------------------------------------------ full screen, files

    fun showCustomView(v: View, cb: WebChromeClient.CustomViewCallback) {
        customCb = cb
        customView = v
    }

    fun hideCustomView() {
        customView = null
        customCb?.onCustomViewHidden()
        customCb = null
    }

    fun chooseFiles(cb: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean {
        fileCb?.onReceiveValue(null)
        fileCb = cb
        return try {
            launchChooser?.invoke(params.createIntent())
            true
        } catch (_: Exception) {
            fileCb = null
            false
        }
    }

    fun fileResult(resultCode: Int, data: Intent?) {
        fileCb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
        fileCb = null
    }

    // ------------------------------------------------------------------ ExtHost

    override fun currentTab(): Tab? = current
    override fun tabById(id: Int): Tab? = tabs.firstOrNull { it.id == id }
    override fun openTab(url: String) {
        newTab(url)
    }

    companion object {
        const val PRIVATE_PROFILE = "udy_private"
    }
}
