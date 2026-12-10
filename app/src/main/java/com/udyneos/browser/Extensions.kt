package com.udyneos.browser

import android.content.Context
import android.net.Uri
import android.webkit.WebView
import androidx.compose.runtime.mutableStateListOf
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

data class ExtInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val dir: File,
    val enabled: Boolean,
    val manifest: JSONObject,
    val popup: String?,
    val warnings: List<String>,
)

interface ExtHost {
    fun currentTab(): Tab?
    fun tabById(id: Int): Tab?
    fun openTab(url: String)
}

/**
 * Experimental Chrome-extension runtime (subset of Manifest V3).
 * Supported: content scripts, action popups, chrome.storage, chrome.downloads.download,
 * chrome.tabs.query/create, chrome.scripting.executeScript (func/files), chrome.i18n basics.
 * Not supported: background service workers, webRequest/declarativeNetRequest, cross-origin
 * fetch privileges, native messaging, most other namespaces.
 */
class ExtensionManager(private val ctx: Context) {
    val root = File(ctx.filesDir, "extensions").also { it.mkdirs() }
    private val dataDir = File(ctx.filesDir, "extdata").also { it.mkdirs() }
    private val sp = ctx.getSharedPreferences("ext", Context.MODE_PRIVATE)
    private val session = HashMap<String, JSONObject>()
    private val token = UUID.randomUUID().toString()
    var host: ExtHost? = null

    val items = mutableStateListOf<ExtInfo>()

    val loader: WebViewAssetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/ext/", WebViewAssetLoader.InternalStoragePathHandler(ctx, root))
        .build()

    init {
        reload()
    }

    // ------------------------------------------------------------------ install / list

    fun reload() {
        items.clear()
        root.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") && File(it, "manifest.json").exists() }
            ?.sortedBy { it.name }?.forEach { d ->
                try {
                    items.add(load(d))
                } catch (_: Exception) {
                }
            }
    }

    private fun readManifest(dir: File): JSONObject =
        JSONObject(File(dir, "manifest.json").readText().removePrefix("\uFEFF"))

    private fun localized(dir: File, mf: JSONObject, s: String): String {
        if (!s.startsWith("__MSG_") || !s.endsWith("__")) return s
        val key = s.removePrefix("__MSG_").removeSuffix("__")
        val langs = listOf(mf.optString("default_locale"), "en", "en_US").filter { it.isNotBlank() }
        for (l in langs) {
            val f = File(dir, "_locales/$l/messages.json")
            if (f.exists()) {
                try {
                    val m = JSONObject(f.readText().removePrefix("\uFEFF"))
                    val k = m.keys().asSequence().firstOrNull { it.equals(key, ignoreCase = true) }
                    if (k != null) return m.getJSONObject(k).optString("message", s)
                } catch (_: Exception) {
                }
            }
        }
        return key
    }

    private fun load(dir: File): ExtInfo {
        val mf = readManifest(dir)
        val id = dir.name
        val action = mf.optJSONObject("action") ?: mf.optJSONObject("browser_action")
        val popup = action?.optString("default_popup")?.takeIf { it.isNotBlank() }
        return ExtInfo(
            id = id,
            name = localized(dir, mf, mf.optString("name", id)),
            version = mf.optString("version"),
            description = localized(dir, mf, mf.optString("description")),
            dir = dir,
            enabled = sp.getBoolean("on_$id", true),
            manifest = mf,
            popup = popup,
            warnings = analyze(dir, mf),
        )
    }

    private val supportedApis = setOf("runtime", "storage", "downloads", "tabs", "scripting", "i18n", "extension")

    private fun analyze(dir: File, mf: JSONObject): List<String> {
        val w = ArrayList<String>()
        if (mf.optInt("manifest_version", 3) != 3) w.add("Manifest V2: only basic features work")
        if (mf.has("background")) w.add("Background script or service worker is not supported")
        val used = sortedSetOf<String>()
        dir.walkTopDown().filter { it.isFile && it.extension == "js" && it.length() < 2_000_000 }.forEach { f ->
            Regex("(?:chrome|browser)\\.([a-zA-Z]+)\\.").findAll(f.readText()).forEach { used.add(it.groupValues[1]) }
        }
        val bad = used.filter { it !in supportedApis }
        if (bad.isNotEmpty()) w.add("Uses APIs that are not supported: " + bad.joinToString(", "))
        return w
    }

    fun setEnabled(id: String, on: Boolean) {
        sp.edit().putBoolean("on_$id", on).apply()
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(enabled = on)
    }

    fun remove(id: String) {
        File(root, id).deleteRecursively()
        dataDir.listFiles()?.filter { it.name.startsWith("$id-") }?.forEach { it.delete() }
        reload()
    }

    /** Installs from a .zip or .crx file. Unpacks safely and replaces an older copy. */
    fun install(uri: Uri): Result<ExtInfo> = try {
        val bytes = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        require(bytes.size in 100..60_000_000) { "File size is not valid" }
        var start = 0
        if (bytes[0] == 'C'.code.toByte() && bytes[1] == 'r'.code.toByte() && bytes[2] == '2'.code.toByte() && bytes[3] == '4'.code.toByte()) {
            fun le(o: Int) = (bytes[o].toInt() and 255) or ((bytes[o + 1].toInt() and 255) shl 8) or
                ((bytes[o + 2].toInt() and 255) shl 16) or ((bytes[o + 3].toInt() and 255) shl 24)
            start = if (le(4) == 3) 12 + le(8) else 16 + le(8) + le(12)
        }
        val tmp = File(root, ".tmp-" + System.nanoTime())
        tmp.mkdirs()
        try {
            var total = 0L
            ZipInputStream(ByteArrayInputStream(bytes, start, bytes.size - start)).use { zis ->
                while (true) {
                    val e = zis.nextEntry ?: break
                    val out = File(tmp, e.name)
                    require(out.canonicalPath.startsWith(tmp.canonicalPath + File.separator)) { "Unsafe path in archive" }
                    if (e.isDirectory) {
                        out.mkdirs()
                    } else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { o ->
                            val buf = ByteArray(16384)
                            while (true) {
                                val n = zis.read(buf)
                                if (n < 0) break
                                total += n
                                require(total < 150_000_000) { "Archive is too large" }
                                o.write(buf, 0, n)
                            }
                        }
                    }
                }
            }
            var base = tmp
            if (!File(base, "manifest.json").exists()) {
                val only = tmp.listFiles()?.singleOrNull { it.isDirectory }
                if (only != null && File(only, "manifest.json").exists()) base = only
            }
            require(File(base, "manifest.json").exists()) { "manifest.json not found" }
            val mf = readManifest(base)
            val name = localized(base, mf, mf.optString("name", "extension"))
            val hash = MessageDigest.getInstance("SHA-256").digest(name.toByteArray()).joinToString("") { "%02x".format(it) }
            val id = "ext" + hash.take(10)
            val target = File(root, id)
            target.deleteRecursively()
            require(base.renameTo(target)) { "Could not store the extension" }
            reload()
            Result.success(items.first { it.id == id })
        } finally {
            tmp.deleteRecursively()
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ------------------------------------------------------------------ injection

    private fun jsEscape(s: String): String {
        val sb = StringBuilder()
        for (c in s) {
            if (".*+?^\${}()|[]\\/".indexOf(c) >= 0) sb.append('\\')
            sb.append(c)
        }
        return sb.toString()
    }

    /** Chrome match pattern -> JS regex source. Null when the pattern is not valid. */
    fun patternToRegex(p: String): String? {
        if (p == "<all_urls>") return "^https?://.*"
        val m = Regex("^(\\*|https?)://(\\*|\\*\\.[^/*]+|[^/*]+)(/.*)$").matchEntire(p) ?: return null
        val (scheme, hostPart, path) = m.destructured
        val s = if (scheme == "*") "https?" else scheme
        val h = when {
            hostPart == "*" -> "[^/:]+"
            hostPart.startsWith("*.") -> "([^/:]+\\.)?" + jsEscape(hostPart.substring(2))
            else -> jsEscape(hostPart)
        }
        val pathRe = jsEscape(path).replace("\\*", ".*")
        return "^$s://$h(:\\d+)?$pathRe$"
    }

    private fun shim(e: ExtInfo) = SHIM
        .replace("__TOKEN__", token)
        .replace("__EXT_ID__", e.id)
        .replace("__MANIFEST__", e.manifest.toString())

    private fun readFiles(e: ExtInfo, names: JSONArray?): String {
        val sb = StringBuilder()
        if (names == null) return ""
        for (i in 0 until names.length()) {
            val f = File(e.dir, names.getString(i))
            if (f.canonicalPath.startsWith(e.dir.canonicalPath + File.separator) && f.isFile) sb.append(f.readText()).append("\n;\n")
        }
        return sb.toString()
    }

    private fun contentScript(e: ExtInfo, c: JSONObject): String? {
        fun regexes(key: String): JSONArray {
            val out = JSONArray()
            val a = c.optJSONArray(key) ?: return out
            for (i in 0 until a.length()) patternToRegex(a.getString(i))?.let { out.put(it) }
            return out
        }
        val matches = regexes("matches")
        if (matches.length() == 0) return null
        val css = StringBuilder()
        c.optJSONArray("css")?.let { arr ->
            for (i in 0 until arr.length()) {
                val f = File(e.dir, arr.getString(i))
                if (f.canonicalPath.startsWith(e.dir.canonicalPath + File.separator) && f.isFile) css.append(f.readText()).append('\n')
            }
        }
        val js = readFiles(e, c.optJSONArray("js"))
        if (js.isBlank() && css.isBlank()) return null
        val runAt = c.optString("run_at", "document_idle")
        val cssJs = if (css.isBlank()) "" else
            "var __s=document.createElement('style');__s.textContent=${JSONObject.quote(css.toString())};(document.head||document.documentElement).appendChild(__s);"
        return """
(function(){
  if (location.protocol !== 'http:' && location.protocol !== 'https:') return;
  if (window.top !== window && ${!c.optBoolean("all_frames", false)}) return;
  var M = $matches, X = ${regexes("exclude_matches")}, h = location.href;
  if (!M.some(function(r){ return new RegExp(r).test(h); })) return;
  if (X.some(function(r){ return new RegExp(r).test(h); })) return;
  var __run = function(){
${shim(e)}
$cssJs
$js
  };
  ${if (runAt == "document_start") "__run();" else "if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', __run); else __run();"}
})();
"""
    }

    /** Registers content scripts and the message bridge on a tab's WebView. */
    fun attach(web: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
        var any = false
        for (e in items.filter { it.enabled }) {
            val cs = e.manifest.optJSONArray("content_scripts") ?: continue
            for (i in 0 until cs.length()) {
                val script = try {
                    contentScript(e, cs.getJSONObject(i))
                } catch (_: Exception) {
                    null
                } ?: continue
                WebViewCompat.addDocumentStartJavaScript(web, script, setOf("*"))
                any = true
            }
        }
        if (any) WebViewCompat.addWebMessageListener(web, "__udyExt", setOf("*"), listener)
    }

    /** Prepares a popup WebView: bridge + chrome shim, restricted to the asset origin. */
    fun attachPopup(web: WebView, e: ExtInfo) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) return
        val origins = setOf("https://appassets.androidplatform.net")
        WebViewCompat.addWebMessageListener(web, "__udyExt", origins, listener)
        WebViewCompat.addDocumentStartJavaScript(web, "(function(){\n${shim(e)}\nwindow.chrome=chrome;window.browser=chrome;})();", origins)
    }

    // ------------------------------------------------------------------ bridge

    private val listener = WebViewCompat.WebMessageListener { _: WebView, message: WebMessageCompat, _: Uri, _: Boolean, reply: JavaScriptReplyProxy ->
        val text = message.data ?: return@WebMessageListener
        try {
            handle(JSONObject(text), reply)
        } catch (_: Exception) {
        }
    }

    private fun respond(reply: JavaScriptReplyProxy, extId: String, callId: Int, result: Any?) {
        val o = JSONObject().put("e", extId).put("i", callId)
        if (result != null) o.put("r", result)
        reply.postMessage(o.toString())
    }

    private fun areaFile(extId: String, area: String) = File(dataDir, "$extId-$area.json")

    private fun readArea(extId: String, area: String): JSONObject {
        if (area == "session") return session.getOrPut(extId) { JSONObject() }
        return try {
            JSONObject(areaFile(extId, area).readText())
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun writeArea(extId: String, area: String, o: JSONObject) {
        if (area == "session") {
            session[extId] = o
            return
        }
        try {
            areaFile(extId, area).writeText(o.toString())
        } catch (_: Exception) {
        }
    }

    private fun keysOf(k: Any?): List<String>? = when (k) {
        null, JSONObject.NULL -> null
        is String -> listOf(k)
        is JSONArray -> (0 until k.length()).map { k.getString(it) }
        is JSONObject -> k.keys().asSequence().toList()
        else -> null
    }

    private fun handle(m: JSONObject, reply: JavaScriptReplyProxy) {
        if (m.optString("t") != token) return
        val id = m.optString("e")
        val e = items.firstOrNull { it.id == id && it.enabled } ?: return
        val call = m.optInt("i")
        val api = m.optString("a")
        val p = m.optJSONObject("p") ?: JSONObject()
        val h = host
        when (api) {
            "storage.get" -> {
                val data = readArea(id, p.optString("area", "local"))
                val keys = p.opt("keys")
                val defaults = keys as? JSONObject
                val out = JSONObject()
                val wanted = keysOf(keys)
                if (wanted == null) {
                    data.keys().forEach { out.put(it, data.get(it)) }
                } else {
                    for (k in wanted) {
                        if (data.has(k)) out.put(k, data.get(k)) else if (defaults != null && defaults.has(k)) out.put(k, defaults.get(k))
                    }
                }
                respond(reply, id, call, out)
            }
            "storage.set" -> {
                val area = p.optString("area", "local")
                val data = readArea(id, area)
                p.optJSONObject("items")?.let { it.keys().forEach { k -> data.put(k, it.get(k)) } }
                writeArea(id, area, data)
                respond(reply, id, call, null)
            }
            "storage.remove" -> {
                val area = p.optString("area", "local")
                val data = readArea(id, area)
                keysOf(p.opt("keys"))?.forEach { data.remove(it) }
                writeArea(id, area, data)
                respond(reply, id, call, null)
            }
            "storage.clear" -> {
                writeArea(id, p.optString("area", "local"), JSONObject())
                respond(reply, id, call, null)
            }
            "downloads.download" -> {
                val url = p.optString("url")
                val ok = url.startsWith("https://") || url.startsWith("http://")
                if (!ok) {
                    respond(reply, id, call, null)
                    return
                }
                val name = p.optString("filename").takeIf { it.isNotBlank() }
                    ?.substringAfterLast('/')?.let { Engine.core.fileNameFromUrl("https://x/" + Uri.encode(it), "") }
                    ?: Engine.core.fileNameFromUrl(url, "")
                val referer = h?.currentTab()?.url ?: ""
                val did = try {
                    Downloads.start(ctx, url, name, "", referer)
                } catch (_: Exception) {
                    null
                }
                respond(reply, id, call, did)
            }
            "tabs.query" -> {
                val t = h?.currentTab()
                val arr = JSONArray()
                if (t != null) arr.put(JSONObject().put("id", t.id).put("url", t.url).put("title", t.title).put("active", true))
                respond(reply, id, call, arr)
            }
            "tabs.create" -> {
                val url = p.optString("url")
                if (url.startsWith("http")) h?.openTab(url)
                respond(reply, id, call, null)
            }
            "scripting.executeScript" -> {
                val tabId = p.optJSONObject("target")?.optInt("tabId", -1) ?: -1
                val t = (if (tabId >= 0) h?.tabById(tabId) else null) ?: h?.currentTab()
                if (t == null) {
                    respond(reply, id, call, JSONArray())
                    return
                }
                val code = StringBuilder()
                val files = p.optJSONArray("files")
                if (files != null) code.append(readFiles(e, files))
                val func = p.optString("func")
                val args = p.optJSONArray("args") ?: JSONArray()
                if (func.isNotBlank() && func != "null") {
                    code.append("(function(){try{var __f=($func);return __f.apply(null,$args);}catch(e){return null;}})()")
                }
                val inline = p.optString("code")
                if (inline.isNotBlank() && inline != "null") code.append(inline)
                t.web.evaluateJavascript(code.toString()) { r ->
                    val v: Any? = try {
                        JSONTokener(r ?: "null").nextValue()
                    } catch (_: Exception) {
                        null
                    }
                    respond(reply, id, call, JSONArray().put(JSONObject().put("result", v ?: JSONObject.NULL)))
                }
            }
            else -> respond(reply, id, call, null)
        }
    }

    companion object {
        private val SHIM = """
var chrome = (function(){
  var T = "__TOKEN__", ID = "__EXT_ID__", MF = __MANIFEST__;
  var pend = {}, seq = 0, bridge = window.__udyExt;
  if (bridge && bridge.addEventListener) {
    bridge.addEventListener('message', function(ev){
      var m; try { m = JSON.parse(ev.data); } catch (x) { return; }
      if (!m || m.e !== ID) return;
      var f = pend[m.i]; if (!f) return; delete pend[m.i]; f(m.r);
    });
  }
  function call(api, params, cb) {
    var run = function(done){
      var i = ++seq; pend[i] = done;
      try { bridge.postMessage(JSON.stringify({t: T, e: ID, i: i, a: api, p: params === undefined ? null : params})); }
      catch (x) { delete pend[i]; done(undefined); }
    };
    if (typeof cb === 'function') { run(function(r){ cb(r); }); return undefined; }
    return new Promise(function(res){ run(res); });
  }
  function ev() { var l = []; return {
    addListener: function(f){ l.push(f); },
    removeListener: function(f){ l = l.filter(function(x){ return x !== f; }); },
    hasListener: function(f){ return l.indexOf(f) >= 0; } }; }
  function area(n) { return {
    get: function(k, cb){ if (typeof k === 'function') { cb = k; k = null; } return call('storage.get', {area: n, keys: k}, cb); },
    set: function(o, cb){ return call('storage.set', {area: n, items: o}, cb); },
    remove: function(k, cb){ return call('storage.remove', {area: n, keys: k}, cb); },
    clear: function(cb){ return call('storage.clear', {area: n}, cb); } }; }
  function lastCb(a) { var c = a[a.length - 1]; return typeof c === 'function' ? c : undefined; }
  var api = {
    runtime: {
      id: ID, lastError: undefined,
      getManifest: function(){ return MF; },
      getURL: function(p){ return 'https://appassets.androidplatform.net/ext/' + ID + '/' + String(p).replace(/^\//, ''); },
      sendMessage: function(){ return call('runtime.sendMessage', null, lastCb(arguments)); },
      onMessage: ev(), onInstalled: ev(),
      connect: function(){ return { postMessage: function(){}, disconnect: function(){}, onMessage: ev(), onDisconnect: ev() }; }
    },
    storage: { local: area('local'), sync: area('sync'), session: area('session'), onChanged: ev() },
    downloads: { download: function(o, cb){ return call('downloads.download', o, cb); }, onChanged: ev() },
    tabs: {
      query: function(q, cb){ return call('tabs.query', q, cb); },
      create: function(o, cb){ return call('tabs.create', o, cb); },
      sendMessage: function(){ return call('runtime.sendMessage', null, lastCb(arguments)); },
      executeScript: function(a, b, c){
        var num = typeof a === 'number', d = num ? b : a, cb = num ? c : b;
        return call('scripting.executeScript', {target: {tabId: num ? a : -1}, code: d && d.code || null, files: d && d.file ? [d.file] : null, args: []}, cb);
      },
      onUpdated: ev(), onActivated: ev()
    },
    scripting: { executeScript: function(inj, cb){
      return call('scripting.executeScript', {target: inj.target || {}, args: inj.args || [], files: inj.files || null, func: inj.func ? String(inj.func) : null}, cb); } },
    i18n: { getMessage: function(k){ return k; }, getUILanguage: function(){ return navigator.language; } },
    extension: { getURL: function(p){ return api.runtime.getURL(p); } }
  };
  return api;
})();
var browser = chrome;
"""
    }
}
