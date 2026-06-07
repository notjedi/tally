package com.notjedi.tally.core.model

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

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

    /** Parses user input (major units) into minor units. */
    fun parseToMinor(input: String): Long {
        val major = input.trim().toDoubleOrNull() ?: 0.0
        return (major * factor).roundToLong()
    }
}
