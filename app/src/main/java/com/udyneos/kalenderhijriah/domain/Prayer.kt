package com.udyneos.kalenderhijriah.domain

import java.time.LocalDate
import java.time.OffsetDateTime
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

data class City(val name: String, val latitude: Double, val longitude: Double)

val CITIES = listOf(
    City("Banda Aceh", 5.55, 95.32), City("Medan", 3.59, 98.67), City("Padang", -0.95, 100.35),
    City("Palembang", -2.99, 104.76), City("Jakarta", -6.21, 106.85), City("Bandung", -6.91, 107.61),
    City("Yogyakarta", -7.80, 110.37), City("Surabaya", -7.26, 112.75), City("Denpasar", -8.65, 115.22),
    City("Pontianak", -0.03, 109.34), City("Makassar", -5.15, 119.43), City("Jayapura", -2.53, 140.72),
)

fun cityNamed(name: String) = CITIES.firstOrNull { it.name == name } ?: CITIES[4]

/** Nomor metode mengikuti AlAdhan. */
val METHODS = linkedMapOf("Kemenag RI" to 20, "Muslim World League" to 3, "Umm al-Qura" to 4, "ISNA" to 2)

enum class Prayer(val label: String, val apiKey: String, val fardhu: Boolean) {
    IMSAK("Imsak", "Imsak", false),
    SUBUH("Subuh", "Fajr", true),
    TERBIT("Terbit", "Sunrise", false),
    DHUHA("Dhuha (perkiraan)", "Sunrise", false),
    DZUHUR("Dzuhur", "Dhuhr", true),
    ASHAR("Ashar", "Asr", true),
    MAGHRIB("Maghrib", "Maghrib", true),
    ISYA("Isya", "Isha", true),
}

data class PrayerDay(val date: LocalDate, val times: Map<Prayer, OffsetDateTime>) {
    /** Koreksi menit dari pengguna. */
    fun tuned(minutes: Map<Prayer, Int>) =
        copy(times = times.mapValues { (p, t) -> t.plusMinutes((minutes[p] ?: 0).toLong()) })
}

fun nextPrayer(days: List<PrayerDay>, now: OffsetDateTime): Pair<Prayer, OffsetDateTime>? =
    days.flatMap { day -> day.times.entries.filter { it.key.fardhu }.map { it.key to it.value } }
        .filter { it.second.isAfter(now) }
        .minByOrNull { it.second.toInstant() }

/** Arah Ka'bah dalam derajat dari utara sejati, searah jarum jam. */
fun qiblaBearing(latitude: Double, longitude: Double): Double {
    val lat = Math.toRadians(latitude)
    val kaabaLat = Math.toRadians(21.4225)
    val delta = Math.toRadians(39.8262 - longitude)
    val angle = atan2(sin(delta), cos(lat) * tan(kaabaLat) - sin(lat) * cos(delta))
    return (Math.toDegrees(angle) + 360) % 360
}
