package com.udyneos.kalenderhijriah.domain

import java.time.Duration
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.chrono.HijrahDate

/** Hitungan umum: nisab emas 85 g, perak 595 g, gabah 653 kg. */
object Zakat {
    private const val RATE = 0.025

    fun wealth(assets: Long, debts: Long, goldPrice: Long): Long {
        val net = assets - debts
        return if (goldPrice > 0 && net >= 85 * goldPrice) (net * RATE).toLong() else 0
    }

    fun income(monthly: Long, goldPrice: Long): Long =
        if (goldPrice > 0 && monthly >= 85 * goldPrice / 12) (monthly * RATE).toLong() else 0

    fun silver(grams: Long, price: Long): Long = if (grams >= 595) (grams * price * RATE).toLong() else 0

    /** Hasil dalam kg. */
    fun harvest(kg: Long, rainFed: Boolean): Long = if (kg >= 653) kg * (if (rainFed) 10 else 5) / 100 else 0

    fun fitrahKg(people: Long): Double = people * 2.5
}

/** Cari tanggal Masehi untuk tanggal Hijriah, mengikuti data server dan koreksi pengguna. */
fun HijriCalculator.toGregorian(target: HijriDate, offset: Int): LocalDate? = runCatching {
    val guess = LocalDate.from(HijrahDate.of(target.year, target.month, 1)).plusDays(target.day - 1L)
    (-8L..8L).map { guess.plusDays(it) }.firstOrNull { dual(it, offset).active == target }
}.getOrNull()

/** Awal sepertiga malam terakhir, dari Maghrib sampai Subuh berikutnya. */
fun lastThird(maghrib: OffsetDateTime, fajr: OffsetDateTime): OffsetDateTime =
    fajr.minus(Duration.between(maghrib, fajr).dividedBy(3))

/** Jumlah hari beruntun sampai hari ini (atau kemarin) yang punya minimal satu catatan "tanggal:ibadah". */
fun streak(log: Set<String>, today: LocalDate): Int {
    val days = log.map { it.substringBefore(':') }.toSet()
    var day = if (today.toString() in days) today else today.minusDays(1)
    var count = 0
    while (day.toString() in days) {
        count++
        day = day.minusDays(1)
    }
    return count
}
