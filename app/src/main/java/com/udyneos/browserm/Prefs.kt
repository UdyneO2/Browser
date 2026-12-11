package com.udyneos.browserm

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

class Prefs(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("udyneos", Context.MODE_PRIVATE)

    var adblock: Boolean
        get() = sp.getBoolean("adblock", true)
        set(v) = sp.edit().putBoolean("adblock", v).apply()

    /** 0 follows the system, 1 light, 2 dark. */
    var theme by mutableIntStateOf(sp.getInt("theme", 0))
        private set

    fun chooseTheme(v: Int) {
        theme = v
        sp.edit().putInt("theme", v).apply()
    }

    /** 0 smooth, 1 fast, 2 none. */
    var motion by mutableIntStateOf(sp.getInt("motion", 0))
        private set

    fun chooseMotion(v: Int) {
        motion = v
        sp.edit().putInt("motion", v).apply()
    }

    var sniffMedia: Boolean
        get() = sp.getBoolean("sniff_media", false)
        set(v) = sp.edit().putBoolean("sniff_media", v).apply()

    var confirmExit: Boolean
        get() = sp.getBoolean("confirm_exit", true)
        set(v) = sp.edit().putBoolean("confirm_exit", v).apply()

    var httpsOnly: Boolean
        get() = sp.getBoolean("https_only", true)
        set(v) = sp.edit().putBoolean("https_only", v).apply()

    /** system | cloudflare | google | quad9 | custom */
    var dns: String
        get() = sp.getString("dns", "system") ?: "system"
        set(v) = sp.edit().putString("dns", v).apply()

    var customDnsIp: String
        get() = sp.getString("dns_ip", "") ?: ""
        set(v) = sp.edit().putString("dns_ip", v).apply()

    var customDnsHost: String
        get() = sp.getString("dns_host", "") ?: ""
        set(v) = sp.edit().putString("dns_host", v).apply()

    var customDnsPath: String
        get() = sp.getString("dns_path", "/dns-query") ?: "/dns-query"
        set(v) = sp.edit().putString("dns_path", v).apply()

    var searchTemplate: String
        get() = sp.getString("search", SEARCH_ENGINES[0].second) ?: SEARCH_ENGINES[0].second
        set(v) = sp.edit().putString("search", v).apply()

    var segments: Int
        get() = sp.getInt("segments", 8)
        set(v) = sp.edit().putInt("segments", v.coerceIn(1, 16)).apply()

    var maxConcurrent: Int
        get() = sp.getInt("max_concurrent", 3)
        set(v) = sp.edit().putInt("max_concurrent", v.coerceIn(1, 8)).apply()

    /** 0 = unlimited */
    var speedLimitKbps: Int
        get() = sp.getInt("speed_kbps", 0)
        set(v) = sp.edit().putInt("speed_kbps", v.coerceAtLeast(0)).apply()

    var listsUpdatedAt: Long
        get() = sp.getLong("lists_at", 0L)
        set(v) = sp.edit().putLong("lists_at", v).apply()

    /** Hosts where blocking is switched off. Stored without a leading "www.". */
    var allowedSites: Set<String>
        get() = sp.getStringSet("allowed_sites", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("allowed_sites", HashSet(v)).apply()

    fun isSiteAllowed(host: String) = host.isNotEmpty() && host.removePrefix("www.") in allowedSites

    fun setSiteAllowed(host: String, allowed: Boolean) {
        val h = host.removePrefix("www.")
        if (h.isEmpty()) return
        allowedSites = if (allowed) allowedSites + h else allowedSites - h
    }

    var catalogUrl: String
        get() = sp.getString("catalog_url", "") ?: ""
        set(v) = sp.edit().putString("catalog_url", v).apply()

    companion object {
        val SEARCH_ENGINES = listOf(
            "DuckDuckGo" to "https://duckduckgo.com/?q=%s",
            "Brave Search" to "https://search.brave.com/search?q=%s",
            "Startpage" to "https://www.startpage.com/do/search?q=%s",
            "Google" to "https://www.google.com/search?q=%s",
        )
    }
}
