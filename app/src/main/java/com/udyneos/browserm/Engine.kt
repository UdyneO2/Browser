package com.udyneos.browserm

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import uniffi.udyneos_core.Core
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executor

/** Process-wide singletons: the Rust core, settings, stores. */
object Engine {
    lateinit var app: Application
    lateinit var prefs: Prefs
    lateinit var core: Core
    lateinit var store: Store
    lateinit var extensions: ExtensionManager

    /** Most recent hosts stopped by the blocker, newest first (for the new-tab ledger). */
    val recentBlocked = mutableStateListOf<String>()

    private val direct = Executor { it.run() }

    fun init(application: Application) {
        app = application
        prefs = Prefs(application)
        core = Core(File(application.filesDir, "core").absolutePath)
        store = Store(application)
        extensions = ExtensionManager(application)
        core.adblockSetEnabled(prefs.adblock)
        core.downloadSetMaxConcurrent(prefs.maxConcurrent.toUInt())
        core.downloadSetSpeedLimit(prefs.speedLimitKbps.toULong() * 1024uL)
        applyDns()
        Thread({ reloadFilters() }, "filters").start()
    }

    var blockedTotal by androidx.compose.runtime.mutableIntStateOf(0)

    fun noteBlocked(host: String) {
        if (host.isBlank()) return
        blockedTotal++
        recentBlocked.remove(host)
        recentBlocked.add(0, host)
        while (recentBlocked.size > 12) recentBlocked.removeAt(recentBlocked.size - 1)
    }

    // ---------------------------------------------------------------- DNS

    /** Applies the DNS setting to the core resolver and to the WebView (through the local proxy). */
    fun applyDns(): String? {
        return try {
            when (prefs.dns) {
                "custom" -> core.dnsSetCustomDoh(prefs.customDnsIp, prefs.customDnsHost, prefs.customDnsPath)
                else -> core.dnsSetProvider(prefs.dns)
            }
            applyProxy()
            null
        } catch (e: Exception) {
            e.message ?: "Pengaturan DNS gagal"
        }
    }

    private fun applyProxy() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
        if (prefs.dns == "system") {
            ProxyController.getInstance().clearProxyOverride(direct, Runnable { })
        } else {
            val port = core.proxyStart().toInt()
            val cfg = ProxyConfig.Builder().addProxyRule("127.0.0.1:$port").build()
            ProxyController.getInstance().setProxyOverride(cfg, direct, Runnable { })
        }
    }

    // ---------------------------------------------------------------- filters

    private val listsDir get() = File(app.filesDir, "lists")

    fun reloadFilters() {
        val sb = StringBuilder()
        try {
            app.assets.open("filters/default.txt").bufferedReader().use { sb.append(it.readText()).append('\n') }
        } catch (_: Exception) {
        }
        listsDir.listFiles()?.filter { it.extension == "txt" }?.forEach {
            try {
                sb.append(it.readText()).append('\n')
            } catch (_: Exception) {
            }
        }
        core.adblockClear()
        core.adblockLoadList(sb.toString())
    }

    /** Downloads the full lists over HTTPS. Blocking: call from a background thread. */
    fun updateFilterLists(): Result<Int> = try {
        listsDir.mkdirs()
        val sources = mapOf(
            "easylist.txt" to "https://easylist.to/easylist/easylist.txt",
            "easyprivacy.txt" to "https://easylist.to/easylist/easyprivacy.txt",
        )
        var ok = 0
        for ((name, url) in sources) {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 15000
            c.readTimeout = 30000
            if (c.responseCode == 200) {
                val tmp = File(listsDir, "$name.tmp")
                c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                if (tmp.length() > 1000) {
                    tmp.renameTo(File(listsDir, name))
                    ok++
                } else {
                    tmp.delete()
                }
            }
            c.disconnect()
        }
        if (ok > 0) {
            reloadFilters()
            prefs.listsUpdatedAt = System.currentTimeMillis()
        }
        Result.success(ok)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun ctx(): Context = app
}
