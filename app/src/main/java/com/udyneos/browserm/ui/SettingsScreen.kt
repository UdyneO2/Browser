package com.udyneos.browserm.ui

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
import com.udyneos.browserm.Engine
import com.udyneos.browserm.Prefs
import com.udyneos.browserm.TabManager

@Composable
fun SettingsScreen(tabs: TabManager, back: () -> Unit) {
    val p = LocalPalette.current
    val ctx = LocalContext.current
    val prefs = Engine.prefs
    var adblock by remember { mutableStateOf(prefs.adblock) }
    var https by remember { mutableStateOf(prefs.httpsOnly) }
    var confirmExit by remember { mutableStateOf(prefs.confirmExit) }
    var sniff by remember { mutableStateOf(prefs.sniffMedia) }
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
        ScreenHeader("Pengaturan", back)

        SectionTitle("Tampilan")
        listOf(0 to "Ikuti sistem", 1 to "Terang", 2 to "Gelap").forEach { (v, label) ->
            ChoiceRow(label, selected = Engine.prefs.theme == v) { Engine.prefs.chooseTheme(v) }
        }
        Hint("Kecepatan animasi")
        listOf(0 to "Halus", 1 to "Cepat", 2 to "Tanpa gerak").forEach { (v, label) ->
            ChoiceRow(label, selected = Engine.prefs.motion == v) { Engine.prefs.chooseMotion(v) }
        }

        SectionTitle("Privasi dan keamanan")
        SettingRow("Blokir iklan dan pelacak", "Permintaan dihentikan sebelum dimuat") {
            UdySwitch(adblock) { adblock = it; prefs.adblock = it; Engine.core.adblockSetEnabled(it) }
        }
        SettingRow("Hanya HTTPS", "Membuka versi terenkripsi situs lebih dulu") {
            UdySwitch(https) { https = it; prefs.httpsOnly = it }
        }
        SettingRow("Tampilkan tombol unduh untuk media", "Menambah tombol di atas halaman saat video atau audio ditemukan") {
            UdySwitch(sniff) { sniff = it; prefs.sniffMedia = it }
        }
        SettingRow("Tanya sebelum keluar", "Menampilkan pertanyaan saat Kembali akan menutup app") {
            UdySwitch(confirmExit) { confirmExit = it; prefs.confirmExit = it }
        }
        SettingRow(
            "Daftar filter",
            if (updated == 0L) "Memakai daftar bawaan yang kecil" else "Diperbarui " + formatTime(updated),
        ) {
            TextAction(if (updating) "Memperbarui…" else "Perbarui sekarang", {
                updating = true
                Thread {
                    val r = Engine.updateFilterLists()
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        updating = false
                        updated = prefs.listsUpdatedAt
                        Toast.makeText(
                            ctx,
                            r.fold({ if (it > 0) "Daftar filter diperbarui" else "Server daftar tidak menjawab" }, { "Pembaruan gagal: " + (it.message ?: "galat jaringan") }),
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                }.start()
            }, enabled = !updating)
        }
        if (allowed.isNotEmpty()) {
            Text("Situs tanpa pemblokiran", style = Ty.label, color = p.dim, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
            allowed.forEach { h ->
                SettingRow(h) {
                    TextAction("Blokir lagi", {
                        prefs.setSiteAllowed(h, false)
                        allowed = prefs.allowedSites.sorted()
                    })
                }
            }
        }
        SettingRow("Hapus data penjelajahan", "Cookie, data situs, cache, dan riwayat") {
            TextAction("Hapus", {
                tabs.clearBrowsingData()
                Toast.makeText(ctx, "Data penjelajahan dihapus", Toast.LENGTH_SHORT).show()
            }, color = p.alert)
        }

        SectionTitle("DNS aman")
        Hint("Nama situs dicari lewat koneksi terenkripsi (DNS over HTTPS). Berlaku untuk halaman dan unduhan.")
        listOf(
            "system" to "Bawaan sistem",
            "cloudflare" to "Cloudflare (1.1.1.1)",
            "google" to "Google (8.8.8.8)",
            "quad9" to "Quad9 (9.9.9.9)",
            "custom" to "Server kustom",
        ).forEach { (id, label) ->
            ChoiceRow(label, selected = dns == id) { if (id == "custom") { dns = id } else applyDns(id) }
        }
        if (dns == "custom") {
            Field("Alamat IP server", ip, { ip = it }, placeholder = "9.9.9.9")
            Field("Nama server", host, { host = it }, placeholder = "dns.quad9.net")
            Field("Path", path, { path = it }, placeholder = "/dns-query")
            Row(Modifier.padding(horizontal = 12.dp)) {
                TextAction("Terapkan", {
                    prefs.customDnsIp = ip.trim(); prefs.customDnsHost = host.trim(); prefs.customDnsPath = path.trim()
                    applyDns("custom")
                })
            }
        }
        dnsError?.let { Text(it, style = Ty.caption, color = p.alert, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }

        SectionTitle("Mesin pencari")
        Prefs.SEARCH_ENGINES.forEach { (name, tpl) ->
            ChoiceRow(name, selected = search == tpl) { search = tpl; prefs.searchTemplate = tpl }
        }

        SectionTitle("Unduhan")
        SettingRow("Koneksi per berkas", "Lebih banyak segmen mengunduh lebih cepat di server yang mengizinkan") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextAction("−", { segments = (segments - 1).coerceAtLeast(1); prefs.segments = segments })
                Text(segments.toString(), style = Ty.bodyStrong, color = p.text)
                TextAction("+", { segments = (segments + 1).coerceAtMost(16); prefs.segments = segments })
            }
        }
        SettingRow("Berkas bersamaan") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextAction("−", { concurrent = (concurrent - 1).coerceAtLeast(1); prefs.maxConcurrent = concurrent; Engine.core.downloadSetMaxConcurrent(concurrent.toUInt()) })
                Text(concurrent.toString(), style = Ty.bodyStrong, color = p.text)
                TextAction("+", { concurrent = (concurrent + 1).coerceAtMost(8); prefs.maxConcurrent = concurrent; Engine.core.downloadSetMaxConcurrent(concurrent.toUInt()) })
            }
        }
        listOf(0 to "Tanpa batas kecepatan", 512 to "512 KB/s", 1024 to "1 MB/s", 2048 to "2 MB/s", 5120 to "5 MB/s").forEach { (kb, label) ->
            ChoiceRow(label, selected = limit == kb) {
                limit = kb
                prefs.speedLimitKbps = kb
                Engine.core.downloadSetSpeedLimit(kb.toULong() * 1024uL)
            }
        }

        SectionTitle("Tentang")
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
        SettingRow("Browserm $ver", "Mesin halaman: Android System WebView $wv")
        if (notes.isNotBlank()) {
            Text("Yang baru", style = Ty.label, color = p.dim, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
            Hint(notes.trim())
        }
        Hint("Perangkat lunak beta. Laporkan masalah sebelum dipakai untuk penjelajahan yang sensitif.", Modifier.padding(bottom = 32.dp))
    }
}
