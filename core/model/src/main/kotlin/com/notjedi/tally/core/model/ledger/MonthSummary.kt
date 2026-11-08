package com.notjedi.tally.core.model.ledger

import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** [spent] is your share only; [fronted] is what you paid for friends that day. */
data class DayTotal(val date: LocalDate, val spent: Money, val income: Money, val fronted: Money = Money.zero(spent.currency))

/** Totals for one [Period]. Transfers and "exclude from reports" rows are never counted. */
data class MonthSummary(
    val period: Period,
    val spent: Money,
    val income: Money,
    /** One entry per day of the period, zero-filled. */
    val days: List<DayTotal>,
) {
    val net: Money get() = income - spent

    /** Paid on behalf of friends this period (on splits you paid). */
    val fronted: Money get() = days.fold(Money.zero(spent.currency)) { acc, d -> acc + d.fronted }

    /**
     * Straight-line projection of month-end spend, or null when [today] is outside the period
     * or nothing has been spent yet.
     */
    fun projectedSpend(today: LocalDate): Money? {
        if (today !in period || spent.isZero) return null
        val elapsed = period.daysElapsed(today)
        val projected = spent.toBigDecimal()
            .multiply(BigDecimal(period.days))
            .divide(BigDecimal(elapsed), 8, RoundingMode.HALF_EVEN)
        return Money.of(projected, spent.currency)
    }

    companion object {
        fun of(period: Period, totals: List<DayTotal>, zero: Money): MonthSummary {
            val byDate = totals.associateBy { it.date }
            val days = period.dates().map { byDate[it] ?: DayTotal(it, zero, zero) }
            return MonthSummary(
                period = period,
                spent = days.fold(zero) { acc, d -> acc + d.spent },
                income = days.fold(zero) { acc, d -> acc + d.income },
                days = days,
            )
        }
    }
}
