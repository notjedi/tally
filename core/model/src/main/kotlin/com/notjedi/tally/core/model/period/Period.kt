package com.notjedi.tally.core.model.period

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * A budgeting month that can start on any day 1–28 (salary-cycle months).
 * With startDay = 25, the "November" period is 25 Oct – 24 Nov. It's named after the month it ends in.
 */
data class Period(val start: LocalDate, val endInclusive: LocalDate, val startDay: Int) {

    init {
        require(startDay in 1..MAX_START_DAY) { "startDay must be 1..$MAX_START_DAY" }
        require(!endInclusive.isBefore(start))
    }

    /** The calendar month this period is named after. */
    val label: YearMonth get() = YearMonth.from(endInclusive)

    val days: Int get() = (ChronoUnit.DAYS.between(start, endInclusive) + 1).toInt()

    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(endInclusive)

    fun previous(): Period = containing(start.minusDays(1), startDay)

    fun next(): Period = containing(endInclusive.plusDays(1), startDay)

    /** Days elapsed including [today], clamped to the period. */
    fun daysElapsed(today: LocalDate): Int = when {
        today.isBefore(start) -> 0
        today.isAfter(endInclusive) -> days
        else -> (ChronoUnit.DAYS.between(start, today) + 1).toInt()
    }

    fun dates(): List<LocalDate> = (0 until days).map { start.plusDays(it.toLong()) }

    companion object {
        const val MAX_START_DAY = 28

        fun containing(date: LocalDate, startDay: Int): Period {
            require(startDay in 1..MAX_START_DAY)
            val start = if (date.dayOfMonth >= startDay) {
                date.withDayOfMonth(startDay)
            } else {
                date.minusMonths(1).withDayOfMonth(startDay)
            }
            return Period(start, start.plusMonths(1).minusDays(1), startDay)
        }
    }
}
