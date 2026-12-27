package com.udyneos.kalenderhijriah.domain

import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/** Hari-hari Masehi yang membentuk satu bulan Hijriah, sudah mengikuti koreksi. */
fun HijriCalculator.monthDays(year: Int, month: Int, offset: Int): List<LocalDate> {
    val first = toGregorian(HijriDate(1, month, year), offset) ?: return emptyList()
    return (0L..30L).map { first.plusDays(it) }
        .takeWhile { dual(it, offset).active.let { h -> h.month == month && h.year == year } }
}

fun shiftMonth(year: Int, month: Int, by: Int): Pair<Int, Int> {
    val index = year * 12 + (month - 1) + by
    return Math.floorDiv(index, 12) to Math.floorMod(index, 12) + 1
}

/** Puasa sunnah terdekat mulai besok. */
fun HijriCalculator.nextFast(today: LocalDate, offset: Int): Pair<LocalDate, String>? =
    (1L..60L).asSequence().map { today.plusDays(it) }.firstNotNullOfOrNull { day ->
        Rules.sunnahFasts(day, dual(day, offset).active).firstOrNull()?.let { day to it }
    }

/** Perkiraan dari tanggal Hijriah, bukan hitungan astronomi. */
fun illumination(hijriDay: Int): Int = ((1 - cos(2 * PI * (hijriDay - 1) / 29.5)) / 2 * 100).roundToInt()
