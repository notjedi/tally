package com.notjedi.tally.ui.edittxn

/**
 * Zero-cost value class holding an amount in minor units (e.g. paise for INR).
 *
 * Digits shift left: `minor = minor * 10 + digit`. Backspace shifts right: `minor / 10`.
 * The decimal key is a no-op because minor-unit entry doesn't need it.
 */
@JvmInline
value class AmountInput(val minor: Long = 0L) {

    fun appendDigit(d: Char): AmountInput {
        if (!d.isDigit()) return this
        val next = minor * 10L + (d - '0')
        return if (next > 99_999_999_999L) this else AmountInput(next)
    }

    fun backspace(): AmountInput = AmountInput(minor / 10L)
}
