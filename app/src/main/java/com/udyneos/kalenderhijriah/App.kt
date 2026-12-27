package com.udyneos.kalenderhijriah

import android.app.Application
import androidx.room.Room
import com.udyneos.kalenderhijriah.data.AppDatabase
import com.udyneos.kalenderhijriah.data.ContentRepository
import com.udyneos.kalenderhijriah.data.HijriRepository
import com.udyneos.kalenderhijriah.data.SettingsStore
import com.udyneos.kalenderhijriah.data.UpdateRepository

class App : Application() {
    val settings by lazy { SettingsStore(this) }
    val hijri by lazy {
        HijriRepository(Room.databaseBuilder(this, AppDatabase::class.java, "hijri.db").build().hijri())
    }
    val content by lazy { ContentRepository(this) }
    val updates by lazy { UpdateRepository(BuildConfig.UPDATE_REPO) }
}
