package com.udyneos.kalenderhijriah.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

data class Settings(
    val onboarded: Boolean = false,
    val offset: Int = 0,
    val themeMode: String = "system",
    val palette: String = "ZAMRUD",
    val dynamicColor: Boolean = false,
    val city: String = "Jakarta",
    val method: String = "Kemenag RI",
    val reminders: Boolean = false,
    val pinned: Set<String> = emptySet(),
    val lastSync: Long = 0,
    val tune: String = "",
    val prayed: Set<String> = emptySet(),
    val lastRead: String = "",
    val bookmarks: Set<String> = emptySet(),
    val arabicSize: Int = 28,
    val tasbih: Int = 0,
    val tasbihTarget: Int = 33,
    val favoriteDuas: Set<String> = emptySet(),
    val habits: Set<String> = emptySet(),
    val notes: String = "{}",
    val qadha: Int = 0,
    val charity: Long = 0,
    val checklist: Set<String> = emptySet(),
    val pinHash: String = "",
    val goldPrice: Long = 0,
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val offset = intPreferencesKey("offset")
        val themeMode = stringPreferencesKey("theme_mode")
        val palette = stringPreferencesKey("palette")
        val dynamic = booleanPreferencesKey("dynamic")
        val city = stringPreferencesKey("city")
        val method = stringPreferencesKey("method")
        val reminders = booleanPreferencesKey("reminders")
        val pinned = stringSetPreferencesKey("pinned")
        val lastSync = longPreferencesKey("last_sync")
        val tune = stringPreferencesKey("tune")
        val prayed = stringSetPreferencesKey("prayed")
        val lastRead = stringPreferencesKey("last_read")
        val bookmarks = stringSetPreferencesKey("bookmarks")
        val arabicSize = intPreferencesKey("arabic_size")
        val tasbih = intPreferencesKey("tasbih")
        val tasbihTarget = intPreferencesKey("tasbih_target")
        val favoriteDuas = stringSetPreferencesKey("favorite_duas")
        val habits = stringSetPreferencesKey("habits")
        val notes = stringPreferencesKey("notes")
        val qadha = intPreferencesKey("qadha")
        val charity = longPreferencesKey("charity")
        val checklist = stringSetPreferencesKey("checklist")
        val pinHash = stringPreferencesKey("pinHash")
        val goldPrice = longPreferencesKey("goldPrice")
    }

    val flow = context.store.data.map(::read)

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            p[Keys.onboarded] ?: d.onboarded,
            p[Keys.offset] ?: d.offset,
            p[Keys.themeMode] ?: d.themeMode,
            p[Keys.palette] ?: d.palette,
            p[Keys.dynamic] ?: d.dynamicColor,
            p[Keys.city] ?: d.city,
            p[Keys.method] ?: d.method,
            p[Keys.reminders] ?: d.reminders,
            p[Keys.pinned] ?: d.pinned,
            p[Keys.lastSync] ?: d.lastSync,
            p[Keys.tune] ?: d.tune,
            p[Keys.prayed] ?: d.prayed,
            p[Keys.lastRead] ?: d.lastRead,
            p[Keys.bookmarks] ?: d.bookmarks,
            p[Keys.arabicSize] ?: d.arabicSize,
            p[Keys.tasbih] ?: d.tasbih,
            p[Keys.tasbihTarget] ?: d.tasbihTarget,
            p[Keys.favoriteDuas] ?: d.favoriteDuas,
            p[Keys.habits] ?: d.habits,
            p[Keys.notes] ?: d.notes,
            p[Keys.qadha] ?: d.qadha,
            p[Keys.charity] ?: d.charity,
            p[Keys.checklist] ?: d.checklist,
            p[Keys.pinHash] ?: d.pinHash,
            p[Keys.goldPrice] ?: d.goldPrice,
        )
    }

    /** Baca dan tulis dalam satu transaksi, jadi ketukan cepat tidak saling menimpa. */
    suspend fun update(change: (Settings) -> Settings) {
        context.store.edit {
            val s = change(read(it))
            it[Keys.onboarded] = s.onboarded
            it[Keys.offset] = s.offset
            it[Keys.themeMode] = s.themeMode
            it[Keys.palette] = s.palette
            it[Keys.dynamic] = s.dynamicColor
            it[Keys.city] = s.city
            it[Keys.method] = s.method
            it[Keys.reminders] = s.reminders
            it[Keys.pinned] = s.pinned
            it[Keys.lastSync] = s.lastSync
            it[Keys.tune] = s.tune
            it[Keys.prayed] = s.prayed
            it[Keys.lastRead] = s.lastRead
            it[Keys.bookmarks] = s.bookmarks
            it[Keys.arabicSize] = s.arabicSize
            it[Keys.tasbih] = s.tasbih
            it[Keys.tasbihTarget] = s.tasbihTarget
            it[Keys.favoriteDuas] = s.favoriteDuas
            it[Keys.habits] = s.habits
            it[Keys.notes] = s.notes
            it[Keys.qadha] = s.qadha
            it[Keys.charity] = s.charity
            it[Keys.checklist] = s.checklist
            it[Keys.pinHash] = s.pinHash
            it[Keys.goldPrice] = s.goldPrice
        }
    }
}
