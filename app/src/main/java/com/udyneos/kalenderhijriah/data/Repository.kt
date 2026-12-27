package com.udyneos.kalenderhijriah.data

import com.udyneos.kalenderhijriah.domain.HijriDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

private interface AladhanApi {
    @GET("v1/gToHCalendar/{month}/{year}")
    suspend fun month(
        @Path("month") month: Int,
        @Path("year") year: Int,
        @Query("calendarMethod") method: String = "UAQ",
    ): ResponseBody
}

private interface GithubApi {
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun latest(@Path("owner") owner: String, @Path("repo") repo: String): ResponseBody
}

data class Release(val version: String, val notes: String, val apkUrl: String)

private val client = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .build()

private fun retrofit(url: String) = Retrofit.Builder().baseUrl(url).client(client).build()

class HijriRepository(private val dao: HijriDao) {
    private val api = retrofit("https://api.aladhan.com/").create(AladhanApi::class.java)

    val days = dao.observeAll().map { rows ->
        rows.associate { LocalDate.ofEpochDay(it.epochDay) to HijriDate(it.day, it.month, it.year) }
    }

    /** Ambil dari bulan lalu sampai 13 bulan ke depan. */
    suspend fun sync(today: LocalDate = LocalDate.now()) = withContext(Dispatchers.IO) {
        val start = YearMonth.from(today).minusMonths(1)
        for (i in 0L..14L) {
            val ym = start.plusMonths(i)
            dao.upsert(parse(api.month(ym.monthValue, ym.year).string()))
        }
    }

    suspend fun clear() = dao.clear()

    private fun parse(json: String): List<HijriDayEntity> {
        val data = JSONObject(json).getJSONArray("data")
        val format = DateTimeFormatter.ofPattern("dd-MM-yyyy")
        return (0 until data.length()).map { i ->
            val item = data.getJSONObject(i)
            val g = LocalDate.parse(item.getJSONObject("gregorian").getString("date"), format)
            val h = item.getJSONObject("hijri")
            HijriDayEntity(
                g.toEpochDay(),
                h.getInt("day"),
                h.getJSONObject("month").getInt("number"),
                h.getInt("year"),
            )
        }
    }
}

class UpdateRepository(private val repo: String) {
    private val api = retrofit("https://api.github.com/").create(GithubApi::class.java)

    /** null artinya belum ada rilis yang bisa diunduh. */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val (owner, name) = repo.split("/")
        try {
            val json = JSONObject(api.latest(owner, name).string())
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") }
            apk?.let {
                Release(json.getString("tag_name"), json.optString("body"), it.getString("browser_download_url"))
            }
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 404) null else throw e
        }
    }
}
