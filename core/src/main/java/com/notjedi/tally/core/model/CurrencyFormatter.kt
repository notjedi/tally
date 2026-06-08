package com.notjedi.tally.core.model

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.pow

class CurrencyFormatter(currencyCode: String, private val locale: Locale) {
    private val currency: Currency = Currency.getInstance(currencyCode)
    val fractionDigits: Int = currency.defaultFractionDigits.coerceAtLeast(0)
    private val factor: Long = 10.0.pow(fractionDigits).toLong()

    val symbol: String get() = currency.getSymbol(locale)

    fun format(money: Money): String {
        val nf = NumberFormat.getCurrencyInstance(locale).apply {
            currency = this@CurrencyFormatter.currency
            minimumFractionDigits = fractionDigits
            maximumFractionDigits = fractionDigits
        }
        return nf.format(money.minor.toDouble() / factor)
    }

    /** Parses user input (major units) into minor units using integer arithmetic to avoid float rounding errors. */
    fun parseToMinor(input: String): Long {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return 0L

        val negative = trimmed.startsWith('-')
        val unsigned = if (negative) trimmed.substring(1) else trimmed

        // Remove any grouping separators (commas for en-US, periods for some locales)
        // Determine the decimal separator from the locale
        val decimalSeparator = java.text.DecimalFormatSymbols(locale).decimalSeparator

        // Strip grouping separators (the opposite of decimal separator)
        val groupingSeparator = java.text.DecimalFormatSymbols(locale).groupingSeparator
        val stripped = unsigned.replace(groupingSeparator.toString(), "")

        val dotIndex = stripped.indexOf(decimalSeparator)
        val intPart: Long
        val fracString: String
        if (dotIndex < 0) {
            intPart = stripped.toLongOrNull() ?: 0L
            fracString = ""
        } else {
            intPart = stripped.substring(0, dotIndex).toLongOrNull() ?: 0L
            fracString = stripped.substring(dotIndex + 1)
        }

        // Pad or truncate fractional part to exactly fractionDigits digits
        val paddedFrac = when {
            fractionDigits == 0 -> ""
            fracString.length >= fractionDigits -> fracString.substring(0, fractionDigits)
            else -> fracString.padEnd(fractionDigits, '0')
        }

        val fracValue = if (paddedFrac.isEmpty()) 0L else paddedFrac.toLongOrNull() ?: 0L
        val result = intPart * factor + fracValue
        return if (negative) -result else result
    }
}
