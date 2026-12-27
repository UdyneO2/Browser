package com.udyneos.kalenderhijriah.data

import org.json.JSONArray
import org.json.JSONObject

/** PIN sengaja tidak ikut dicadangkan. */
object Backup {
    fun export(s: Settings): String = JSONObject()
        .put("app", "kalender-hijriah")
        .put("offset", s.offset).put("themeMode", s.themeMode).put("palette", s.palette)
        .put("city", s.city).put("method", s.method).put("tune", s.tune)
        .put("pinned", JSONArray(s.pinned)).put("prayed", JSONArray(s.prayed))
        .put("lastRead", s.lastRead).put("bookmarks", JSONArray(s.bookmarks))
        .put("favoriteDuas", JSONArray(s.favoriteDuas)).put("habits", JSONArray(s.habits))
        .put("notes", JSONObject(s.notes)).put("qadha", s.qadha).put("charity", s.charity)
        .put("checklist", JSONArray(s.checklist)).put("goldPrice", s.goldPrice)
        .toString(2)

    /** Melempar galat kalau berkasnya bukan cadangan aplikasi ini. */
    fun restore(text: String, current: Settings): Settings {
        val o = JSONObject(text)
        require(o.getString("app") == "kalender-hijriah")
        fun set(key: String) = o.getJSONArray(key).let { a -> (0 until a.length()).map(a::getString).toSet() }
        return current.copy(
            offset = o.getInt("offset").coerceIn(-3, 3), themeMode = o.getString("themeMode"),
            palette = o.getString("palette"), city = o.getString("city"), method = o.getString("method"),
            tune = o.getString("tune"), pinned = set("pinned"), prayed = set("prayed"),
            lastRead = o.getString("lastRead"), bookmarks = set("bookmarks"),
            favoriteDuas = set("favoriteDuas"), habits = set("habits"),
            notes = o.getJSONObject("notes").toString(), qadha = o.getInt("qadha"),
            charity = o.getLong("charity"), checklist = set("checklist"), goldPrice = o.getLong("goldPrice"),
        )
    }
}
