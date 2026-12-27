package com.udyneos.kalenderhijriah.data

import android.content.Context
import com.udyneos.kalenderhijriah.domain.City
import com.udyneos.kalenderhijriah.domain.Prayer
import com.udyneos.kalenderhijriah.domain.PrayerDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.util.concurrent.TimeUnit

data class Surah(val number: Int, val name: String, val arabic: String, val ayahCount: Int)

data class Ayah(
    val number: Int,
    val arabic: String,
    val latin: String,
    val translation: String,
    val audio: String,
    val juz: Int,
    val sajda: Boolean,
)

data class Dua(
    val id: String,
    val title: String,
    val arabic: String,
    val latin: String,
    val translation: String,
    val notes: String,
    val source: String,
)

val DUA_CATEGORIES = linkedMapOf(
    "morning-dhikr" to "Dzikir pagi",
    "evening-dhikr" to "Dzikir petang",
    "dhikr-after-salah" to "Setelah sholat",
    "daily-dua" to "Doa harian",
    "selected-dua" to "Doa pilihan",
)

/** Jadwal sholat, Al-Qur'an, dan doa. Yang dari internet disimpan sebagai berkas untuk dipakai offline. */
class ContentRepository(private val context: Context) {
    private val client = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val dir get() = File(context.filesDir, "content").apply { mkdirs() }

    private fun download(url: String, target: File) {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val part = File(target.path + ".part")
            response.body!!.byteStream().use { input -> part.outputStream().use { input.copyTo(it) } }
            if (!part.renameTo(target)) throw IOException("Gagal menyimpan")
        }
    }

    private fun cached(name: String, url: String): String {
        val file = File(dir, name)
        if (!file.exists()) download(url, file)
        return file.readText()
    }

    suspend fun prayerMonth(month: YearMonth, city: City, method: Int): List<PrayerDay> = withContext(Dispatchers.IO) {
        val json = cached(
            "prayer_${month}_${city.name.replace(' ', '-')}_$method.json",
            "https://api.aladhan.com/v1/calendar/${month.year}/${month.monthValue}" +
                "?latitude=${city.latitude}&longitude=${city.longitude}&method=$method&iso8601=true",
        )
        val data = JSONObject(json).getJSONArray("data")
        (0 until data.length()).map { i ->
            val timings = data.getJSONObject(i).getJSONObject("timings")
            val times = Prayer.entries.associateWith { p ->
                val t = OffsetDateTime.parse(timings.getString(p.apiKey).substringBefore(' '))
                if (p == Prayer.DHUHA) t.plusMinutes(20) else t
            }
            PrayerDay(LocalDate.of(month.year, month.monthValue, i + 1), times)
        }
    }

    suspend fun surahs(): List<Surah> = withContext(Dispatchers.IO) {
        val data = JSONObject(cached("surah_list.json", "https://api.alquran.cloud/v1/surah")).getJSONArray("data")
        data.objects().map {
            Surah(it.getInt("number"), it.getString("englishName"), it.getString("name"), it.getInt("numberOfAyahs"))
        }
    }

    suspend fun ayahs(surah: Int): List<Ayah> = withContext(Dispatchers.IO) {
        val json = cached(
            "surah_$surah.json",
            "https://api.alquran.cloud/v1/surah/$surah/editions/quran-uthmani,en.transliteration,id.indonesian,ar.alafasy",
        )
        val editions = JSONObject(json).getJSONArray("data").objects()
            .associate { it.getJSONObject("edition").getString("identifier") to it.getJSONArray("ayahs").objects() }
        val arabic = editions.getValue("quran-uthmani")
        arabic.mapIndexed { i, a ->
            Ayah(
                a.getInt("numberInSurah"),
                a.getString("text"),
                editions.getValue("en.transliteration")[i].getString("text"),
                editions.getValue("id.indonesian")[i].getString("text"),
                editions.getValue("ar.alafasy")[i].optString("audio"),
                a.getInt("juz"),
                a.optString("sajda", "false") != "false",
            )
        }
    }

    suspend fun audio(surah: Int, ayah: Ayah): File = withContext(Dispatchers.IO) {
        File(dir, "audio_${surah}_${ayah.number}.mp3").also { if (!it.exists()) download(ayah.audio, it) }
    }

    fun duas(category: String): List<Dua> {
        val text = context.assets.open("dua/$category.json").bufferedReader().use { it.readText() }
        return JSONArray(text).objects().mapIndexed { i, o ->
            fun field(key: String) = if (o.isNull(key)) "" else o.optString(key)
            Dua("$category:$i", field("title"), field("arabic"), field("latin"), field("translation"), field("notes"), field("source"))
        }
    }

    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
}
