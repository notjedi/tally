package com.notjedi.tally.core.model.period

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PeriodTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test
    fun `calendar month when start day is 1`() {
        val p = Period.containing(d("2026-11-24"), 1)
        assertEquals(d("2026-11-01"), p.start)
        assertEquals(d("2026-11-30"), p.endInclusive)
        assertEquals(30, p.days)
        assertEquals(YearMonth.of(2026, 11), p.label)
    }

    @Test
    fun `salary cycle is named after the month it ends in`() {
        val p = Period.containing(d("2026-11-10"), 25)
        assertEquals(d("2026-10-25"), p.start)
        assertEquals(d("2026-11-24"), p.endInclusive)
        assertEquals(YearMonth.of(2026, 11), p.label)
    }

    @Test
    fun `on the start day a new period begins`() {
        val p = Period.containing(d("2026-11-25"), 25)
        assertEquals(d("2026-11-25"), p.start)
        assertEquals(YearMonth.of(2026, 12), p.label)
    }

    @Test
    fun `crosses year end`() {
        val p = Period.containing(d("2027-01-05"), 25)
        assertEquals(d("2026-12-25"), p.start)
        assertEquals(d("2027-01-24"), p.endInclusive)
    }

    @Test
    fun `february with start 28`() {
        val p = Period.containing(d("2027-02-28"), 28)
        assertEquals(d("2027-02-28"), p.start)
        assertEquals(d("2027-03-27"), p.endInclusive)
        assertEquals(28, p.days)
    }

    @Test
    fun `previous and next are contiguous`() {
        val p = Period.containing(d("2026-11-10"), 25)
        assertEquals(p.start.minusDays(1), p.previous().endInclusive)
        assertEquals(p.endInclusive.plusDays(1), p.next().start)
    }

    @Test
    fun `days elapsed is clamped`() {
        val p = Period.containing(d("2026-11-10"), 1)
        assertEquals(10, p.daysElapsed(d("2026-11-10")))
        assertEquals(0, p.daysElapsed(d("2026-10-01")))
        assertEquals(30, p.daysElapsed(d("2027-01-01")))
    }

    @Test
    fun `contains`() {
        val p = Period.containing(d("2026-11-10"), 1)
        assertTrue(d("2026-11-30") in p)
        assertFalse(d("2026-12-01") in p)
    }
}
