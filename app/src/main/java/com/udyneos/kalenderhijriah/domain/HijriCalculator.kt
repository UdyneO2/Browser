package com.udyneos.kalenderhijriah.domain

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/**
 * Koreksi dihitung dengan mengambil tanggal Hijriah dari hari Masehi yang digeser,
 * jadi pergantian bulan 29/30 hari tetap benar.
 */
class HijriCalculator(private val server: Map<LocalDate, HijriDate>) {

    fun reference(date: LocalDate): HijriDate = server[date] ?: device(date)

    fun dual(date: LocalDate, offset: Int): DualDate {
        val shifted = date.plusDays(offset.toLong())
        return DualDate(date, reference(date), reference(shifted), offset, date in server && shifted in server)
    }

    /** Hari besar berikutnya dalam 400 hari, satu kali per nama. */
    fun upcoming(from: LocalDate, offset: Int): List<Pair<IslamicEvent, LocalDate>> {
        val found = LinkedHashMap<String, Pair<IslamicEvent, LocalDate>>()
        for (i in 0L..400L) {
            val day = from.plusDays(i)
            Rules.eventsOn(dual(day, offset).active).forEach { found.getOrPut(it.name) { it to day } }
        }
        return found.values.toList()
    }

    companion object {
        /** Cadangan offline: Umm al-Qura bawaan Java. */
        fun device(date: LocalDate): HijriDate {
            val h = HijrahDate.from(date)
            return HijriDate(
                h.get(ChronoField.DAY_OF_MONTH),
                h.get(ChronoField.MONTH_OF_YEAR),
                h.get(ChronoField.YEAR),
            )
        }
    }
}
