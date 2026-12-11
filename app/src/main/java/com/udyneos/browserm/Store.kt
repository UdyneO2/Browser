package com.udyneos.browserm

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Entry(val url: String, val title: String, val time: Long)

/** History and bookmarks, kept as small JSON files in app-private storage. */
class Store(ctx: Context) {
    private val histFile = File(ctx.filesDir, "history.json")
    private val markFile = File(ctx.filesDir, "bookmarks.json")
    val history = mutableStateListOf<Entry>()
    val bookmarks = mutableStateListOf<Entry>()

    init {
        history.addAll(read(histFile))
        bookmarks.addAll(read(markFile))
    }

    private fun read(f: File): List<Entry> = try {
        val a = JSONArray(f.readText())
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Entry(o.getString("url"), o.optString("title"), o.optLong("time"))
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun write(f: File, list: List<Entry>) {
        try {
            val a = JSONArray()
            list.forEach { a.put(JSONObject().put("url", it.url).put("title", it.title).put("time", it.time)) }
            val tmp = File(f.path + ".tmp")
            tmp.writeText(a.toString())
            tmp.renameTo(f)
        } catch (_: Exception) {
        }
    }

    fun addHistory(url: String, title: String) {
        if (!url.startsWith("http")) return
        val first = history.firstOrNull()
        if (first != null && first.url == url) {
            history[0] = first.copy(title = title.ifBlank { first.title }, time = System.currentTimeMillis())
        } else {
            history.add(0, Entry(url, title, System.currentTimeMillis()))
            while (history.size > 500) history.removeAt(history.size - 1)
        }
        write(histFile, history)
    }

    fun clearHistory() {
        history.clear()
        write(histFile, history)
    }

    fun removeHistory(e: Entry) {
        history.remove(e)
        write(histFile, history)
    }

    fun isBookmarked(url: String) = bookmarks.any { it.url == url }

    /** Returns true if the page is bookmarked after the call. */
    fun toggleBookmark(url: String, title: String): Boolean {
        val existing = bookmarks.firstOrNull { it.url == url }
        val now = if (existing != null) {
            bookmarks.remove(existing)
            false
        } else {
            bookmarks.add(0, Entry(url, title, System.currentTimeMillis()))
            true
        }
        write(markFile, bookmarks)
        return now
    }

    fun removeBookmark(e: Entry) {
        bookmarks.remove(e)
        write(markFile, bookmarks)
    }
}
