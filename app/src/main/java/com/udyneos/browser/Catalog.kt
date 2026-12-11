package com.udyneos.browser

import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** One entry of a remote extension list. Support is computed from what the list declares. */
data class CatalogItem(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val url: String,
    val sha256: String,
    val assessment: Assessment,
)

/**
 * Remote list format (JSON, served over https):
 * {"extensions":[{"id":"x","name":"X","version":"1.0","description":"...","url":"https://.../x.zip",
 *   "sha256":"...", "manifest_version":3, "background":false, "content_scripts":true, "popup":false,
 *   "apis":["storage"], "permissions":["storage"]}]}
 */
object Catalog {
    private const val MAX_LIST = 1_000_000
    private const val MAX_FILE = 60_000_000

    private fun open(url: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Only https addresses are allowed" }
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        return c
    }

    private fun strings(o: JSONObject, key: String): Set<String> {
        val a = o.optJSONArray(key) ?: return emptySet()
        return (0 until a.length()).map { a.optString(it) }.toSet()
    }

    /** Blocking. Call from a background thread. */
    fun fetch(listUrl: String): Result<List<CatalogItem>> = try {
        val c = open(listUrl)
        try {
            require(c.responseCode == 200) { "The list server answered ${c.responseCode}" }
            val bytes = c.inputStream.use { it.readNBytes(MAX_LIST + 1) }
            require(bytes.size <= MAX_LIST) { "The list is too large" }
            val arr = JSONObject(String(bytes)).getJSONArray("extensions")
            Result.success(
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.getJSONObject(i)
                    val url = o.optString("url")
                    val name = o.optString("name")
                    if (!url.startsWith("https://") || name.isBlank()) return@mapNotNull null
                    val runnable = o.optBoolean("content_scripts", false) || o.optBoolean("popup", false)
                    CatalogItem(
                        id = o.optString("id", name),
                        name = name,
                        version = o.optString("version"),
                        description = o.optString("description"),
                        url = url,
                        sha256 = o.optString("sha256").lowercase(),
                        assessment = assess(
                            o.optInt("manifest_version", 3), o.optBoolean("background", false),
                            strings(o, "apis"), strings(o, "permissions"), runnable,
                        ),
                    )
                },
            )
        } finally {
            c.disconnect()
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Downloads the package, checks its hash when the list gives one, then installs it. Blocking. */
    fun install(item: CatalogItem): Result<ExtInfo> {
        val tmp = File(Engine.app.cacheDir, "ext-download.pkg")
        return try {
            val c = open(item.url)
            try {
                require(c.responseCode == 200) { "The download server answered ${c.responseCode}" }
                val md = MessageDigest.getInstance("SHA-256")
                var total = 0L
                c.inputStream.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(16384)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            total += n
                            require(total <= MAX_FILE) { "The file is too large" }
                            md.update(buf, 0, n)
                            out.write(buf, 0, n)
                        }
                    }
                }
                val hash = md.digest().joinToString("") { "%02x".format(it) }
                require(item.sha256.isEmpty() || item.sha256 == hash) { "The file does not match the hash in the list" }
            } finally {
                c.disconnect()
            }
            Engine.extensions.install(Uri.fromFile(tmp))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            tmp.delete()
        }
    }
}
