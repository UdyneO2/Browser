package com.udyneos.kalenderhijriah.domain

import java.time.DayOfWeek
import java.time.LocalDate

val HIJRI_MONTHS = listOf(
    "Muharram", "Safar", "Rabiul Awal", "Rabiul Akhir", "Jumadil Awal", "Jumadil Akhir",
    "Rajab", "Syakban", "Ramadan", "Syawal", "Zulkaidah", "Zulhijah",
)

data class HijriDate(val day: Int, val month: Int, val year: Int) {
    val monthName: String get() = HIJRI_MONTHS[month - 1]
    override fun toString() = "$day $monthName $year H"
}

/** [reference] murni tanpa koreksi; [active] sudah digeser sesuai pilihan pengguna. */
data class DualDate(
    val gregorian: LocalDate,
    val reference: HijriDate,
    val active: HijriDate,
    val offset: Int,
    val fromServer: Boolean,
)

data class IslamicEvent(val name: String, val month: Int, val day: Int)

val EVENTS = listOf(
    IslamicEvent("Tahun Baru Islam", 1, 1),
    IslamicEvent("Puasa Tasua", 1, 9),
    IslamicEvent("Puasa Asyura", 1, 10),
    IslamicEvent("Maulid Nabi Muhammad SAW", 3, 12),
    IslamicEvent("Isra Mikraj", 7, 27),
    IslamicEvent("Nisfu Syakban", 8, 15),
    IslamicEvent("Awal Ramadan", 9, 1),
    IslamicEvent("Nuzulul Quran", 9, 17),
    IslamicEvent("Idul Fitri", 10, 1),
    IslamicEvent("Puasa Arafah", 12, 9),
    IslamicEvent("Idul Adha", 12, 10),
)

object Rules {
    const val MIN_OFFSET = -3
    const val MAX_OFFSET = 3

    fun clampOffset(value: Int) = value.coerceIn(MIN_OFFSET, MAX_OFFSET)

    fun eventsOn(h: HijriDate) = EVENTS.filter { it.month == h.month && it.day == h.day }

    /** Kosong kalau hari itu tidak ada anjuran puasa sunnah, atau puasa justru dilarang. */
    fun sunnahFasts(g: LocalDate, h: HijriDate): List<String> {
        val forbidden = (h.month == 10 && h.day == 1) || (h.month == 12 && h.day in 10..13)
        if (forbidden || h.month == 9) return emptyList()
        return buildList {
            if (g.dayOfWeek == DayOfWeek.MONDAY) add("Puasa Senin")
            if (g.dayOfWeek == DayOfWeek.THURSDAY) add("Puasa Kamis")
            if (h.day in 13..15) add("Ayyamul Bidh")
            if (h.month == 1 && h.day == 9) add("Puasa Tasua")
            if (h.month == 1 && h.day == 10) add("Puasa Asyura")
            if (h.month == 12 && h.day == 9) add("Puasa Arafah")
            if (h.month == 10 && h.day >= 2) add("Bisa dipakai puasa 6 hari Syawal")
        }
    }

    fun isNewerVersion(latest: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
