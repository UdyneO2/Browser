package com.udyneos.kalenderhijriah

import com.udyneos.kalenderhijriah.domain.HijriCalculator
import com.udyneos.kalenderhijriah.domain.HijriDate
import com.udyneos.kalenderhijriah.domain.Rules
import com.udyneos.kalenderhijriah.domain.qiblaBearing
import com.udyneos.kalenderhijriah.domain.Zakat
import com.udyneos.kalenderhijriah.domain.streak
import com.udyneos.kalenderhijriah.domain.monthDays
import com.udyneos.kalenderhijriah.domain.shiftMonth
import com.udyneos.kalenderhijriah.domain.toGregorian
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RulesTest {
    private val day = LocalDate.of(2027, 1, 1)

    @Test fun offsetCrossesMonthEnd() {
        val calc = HijriCalculator(mapOf(day to HijriDate(29, 7, 1448), day.plusDays(1) to HijriDate(1, 8, 1448)))
        val dual = calc.dual(day, 1)
        assertEquals(HijriDate(29, 7, 1448), dual.reference)
        assertEquals(HijriDate(1, 8, 1448), dual.active)
        assertTrue(dual.fromServer)
    }

    @Test fun offsetIsClamped() {
        assertEquals(3, Rules.clampOffset(9))
        assertEquals(-3, Rules.clampOffset(-9))
    }

    @Test fun noFastingOnEid() {
        assertTrue(Rules.sunnahFasts(day, HijriDate(1, 10, 1448)).isEmpty())
        assertTrue(Rules.sunnahFasts(day, HijriDate(13, 12, 1448)).isEmpty())
    }

    @Test fun versionCompare() {
        assertTrue(Rules.isNewerVersion("v1.10.0", "1.9.9"))
        assertFalse(Rules.isNewerVersion("v1.0.0", "1.0.0"))
    }

    @Test fun qiblaFromJakarta() {
        assertEquals(295.0, qiblaBearing(-6.21, 106.85), 1.0)
    }

    @Test fun zakatBelowNisabIsZero() {
        assertEquals(0L, Zakat.wealth(84_000, 0, 1_000))
        assertEquals(2_500L, Zakat.wealth(100_000, 0, 1_000))
    }

    @Test fun hijriRoundTrip() {
        val calc = HijriCalculator(emptyMap())
        val target = calc.dual(day, 1).active
        assertEquals(day, calc.toGregorian(target, 1))
    }

    @Test fun streakCountsFromYesterday() {
        assertEquals(2, streak(setOf("2026-12-31:a", "2026-12-30:b", "2026-12-28:a"), day))
    }

    @Test fun hijriMonthHasWholeDays() {
        val calc = HijriCalculator(emptyMap())
        val today = calc.reference(day)
        val days = calc.monthDays(today.year, today.month, 0)
        assertTrue(days.size in 29..30)
        assertEquals(1, calc.reference(days.first()).day)
        assertEquals(1448 to 1, shiftMonth(1447, 12, 1))
    }
}
