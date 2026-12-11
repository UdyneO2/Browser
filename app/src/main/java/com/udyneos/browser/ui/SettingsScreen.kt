package com.udyneos.browser.ui

import android.webkit.WebView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.udyneos.browser.Engine
import com.udyneos.browser.Prefs
import com.udyneos.browser.TabManager

@Composable
fun SettingsScreen(tabs: TabManager, back: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val prefs = Engine.prefs
    var adblock by remember { mutableStateOf(prefs.adblock) }
    var https by remember { mutableStateOf(prefs.httpsOnly) }
    var dns by remember { mutableStateOf(prefs.dns) }
    var dnsError by remember { mutableStateOf<String?>(null) }
    var ip by remember { mutableStateOf(prefs.customDnsIp) }
    var host by remember { mutableStateOf(prefs.customDnsHost) }
    var path by remember { mutableStateOf(prefs.customDnsPath) }
    var search by remember { mutableStateOf(prefs.searchTemplate) }
    var segments by remember { mutableStateOf(prefs.segments) }
    var concurrent by remember { mutableStateOf(prefs.maxConcurrent) }
    var limit by remember { mutableStateOf(prefs.speedLimitKbps) }
    var updating by remember { mutableStateOf(false) }
    var updated by remember { mutableStateOf(prefs.listsUpdatedAt) }
    var allowed by remember { mutableStateOf(prefs.allowedSites.sorted()) }

    fun applyDns(v: String) {
        dns = v
        prefs.dns = v
        dnsError = Engine.applyDns()
    }

    Column(Modifier.fillMaxSize().background(p.bg).systemBarsPadding().verticalScroll(rememberScrollState())) {
        ScreenHeader("Settings", back)

        SectionTitle("Privacy and security")
        SettingRow("Block ads and trackers", "Requests are stopped before they load") {
            UdySwitch(adblock) { adblock = it; prefs.adblock = it; Engine.core.adblockSetEnabled(it) }
        }
        SettingRow("HTTPS only", "Opens the encrypted version of a site first") {
            UdySwitch(https) { https = it; prefs.httpsOnly = it }
        }
        SettingRow(
            "Filter lists",
            if (updated == 0L) "Using the small built-in list" else "Updated " + formatTime(updated),
        ) {
            TextAction(if (updating) "Updating…" else "Update now", {
                updating = true
                Thread {
                    val r = Engine.updateFilterLists()
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        updating = false
                        updated = prefs.listsUpdatedAt
                        Toast.makeText(
                            ctx,
                            r.fold({ if (it > 0) "Filter lists updated" else "The list server did not respond" }, { "Update failed: " + (it.message ?: "network error") }),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }.start()
            }, enabled = !updating)
        }
        if (allowed.isNotEmpty()) {
            Text("Sites without blocking", style = Ty.label, color = p.dim, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
            allowed.forEach { h ->
                SettingRow(h) {
                    TextAction("Block again", {
                        prefs.setSiteAllowed(h, false)
                        allowed = prefs.allowedSites.sorted()
                    })
                }
            }
        }
        SettingRow("Clear browsing data", "Cookies, site data, cache and history") {
            TextAction("Clear", {
                tabs.clearBrowsingData()
                Toast.makeText(ctx, "Browsing data cleared", Toast.LENGTH_SHORT).show()
            }, color = p.alert)
        }

        SectionTitle("Secure DNS")
        Hint("Names are looked up over an encrypted connection (DNS over HTTPS). This applies to pages and downloads.")
        listOf(
            "system" to "System default",
            "cloudflare" to "Cloudflare (1.1.1.1)",
            "google" to "Google (8.8.8.8)",
            "quad9" to "Quad9 (9.9.9.9)",
            "custom" to "Custom server",
        ).forEach { (id, label) ->
            ChoiceRow(label, selected = dns == id) { if (id == "custom") { dns = id } else applyDns(id) }
        }
        if (dns == "custom") {
            Field("Server IP address", ip, { ip = it }, placeholder = "9.9.9.9")
            Field("Server name", host, { host = it }, placeholder = "dns.quad9.net")
            Field("Path", path, { path = it }, placeholder = "/dns-query")
            Row(Modifier.padding(horizontal = 12.dp)) {
                TextAction("Apply", {
                    prefs.customDnsIp = ip.trim(); prefs.customDnsHost = host.trim(); prefs.customDnsPath = path.trim()
                    applyDns("custom")
                })
            }
        }
        dnsError?.let { Text(it, style = Ty.caption, color = p.alert, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }

        SectionTitle("Search engine")
        Prefs.SEARCH_ENGINES.forEach { (name, tpl) ->
            ChoiceRow(name, selected = search == tpl) { search = tpl; prefs.searchTemplate = tpl }
        }

        SectionTitle("Downloads")
        SettingRow("Connections per file", "More segments download faster on servers that allow it") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextAction("−", { segments = (segments - 1).coerceAtLeast(1); prefs.segments = segments })
                Text(segments.toString(), style = Ty.bodyStrong, color = p.text)
                TextAction("+", { segments = (segments + 1).coerceAtMost(16); prefs.segments = segments })
            }
        }
        SettingRow("Files at the same time") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextAction("−", { concurrent = (concurrent - 1).coerceAtLeast(1); prefs.maxConcurrent = concurrent; Engine.core.downloadSetMaxConcurrent(concurrent.toUInt()) })
                Text(concurrent.toString(), style = Ty.bodyStrong, color = p.text)
                TextAction("+", { concurrent = (concurrent + 1).coerceAtMost(8); prefs.maxConcurrent = concurrent; Engine.core.downloadSetMaxConcurrent(concurrent.toUInt()) })
            }
        }
        listOf(0 to "No speed limit", 512 to "512 KB/s", 1024 to "1 MB/s", 2048 to "2 MB/s", 5120 to "5 MB/s").forEach { (kb, label) ->
            ChoiceRow(label, selected = limit == kb) {
                limit = kb
                prefs.speedLimitKbps = kb
                Engine.core.downloadSetSpeedLimit(kb.toULong() * 1024uL)
            }
        }

        SectionTitle("About")
        val wv = try {
            WebView.getCurrentWebViewPackage()?.versionName ?: "unknown"
        } catch (_: Exception) {
            "unknown"
        }
        val ver = try {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
        val notes = try {
            ctx.assets.open("changelog.txt").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            ""
        }
        SettingRow("Udyneos $ver", "Page engine: Android System WebView $wv")
        if (notes.isNotBlank()) {
            Text("What's new", style = Ty.label, color = p.dim, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
            Hint(notes.trim())
        }
        Hint("Beta software. Report problems before relying on it for sensitive browsing.", Modifier.padding(bottom = 32.dp))
    }
}
