package com.notjedi.tally.core.model.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Currency

/** ISO 4217 currency code, e.g. "INR". */
@JvmInline
value class CurrencyCode(val value: String) {
    init {
        require(value.length == 3 && value.all { it in 'A'..'Z' }) { "Not an ISO 4217 code: $value" }
    }

    override fun toString() = value
}

/** A currency and how many minor-unit digits it has (INR → 2, JPY → 0). */
data class CurrencyUnit(val code: CurrencyCode, val fractionDigits: Int) {
    init {
        require(fractionDigits in 0..4) { "Unsupported fraction digits: $fractionDigits" }
    }

    companion object {
        val INR = of("INR")

        /** Looks the currency up in the JDK's ISO 4217 table. */
        fun of(code: String): CurrencyUnit {
            val jdk = Currency.getInstance(code)
            return CurrencyUnit(CurrencyCode(jdk.currencyCode), jdk.defaultFractionDigits.coerceAtLeast(0))
        }
    }
}

/**
 * An amount of money in minor units (paise for INR). Never floating point.
 * Arithmetic between different currencies throws: conversion is always explicit.
 */
data class Money(val minor: Long, val currency: CurrencyUnit) : Comparable<Money> {

    operator fun plus(other: Money): Money = Money(Math.addExact(minor, other.sameCurrency().minor), currency)

    operator fun minus(other: Money): Money = Money(Math.subtractExact(minor, other.sameCurrency().minor), currency)

    operator fun unaryMinus(): Money = Money(Math.negateExact(minor), currency)

    override fun compareTo(other: Money): Int = minor.compareTo(other.sameCurrency().minor)

    val isZero get() = minor == 0L
    val isPositive get() = minor > 0L
    val isNegative get() = minor < 0L

    fun abs(): Money = if (minor < 0) -this else this

    /** Exact decimal value, e.g. 3840.50 for 384050 paise. */
    fun toBigDecimal(): BigDecimal = BigDecimal.valueOf(minor, currency.fractionDigits)

    private fun Money.sameCurrency(): Money {
        require(currency == this@Money.currency) { "Currency mismatch: ${this@Money.currency.code} vs ${currency.code}" }
        return this
    }

    override fun toString() = "${toBigDecimal().toPlainString()} ${currency.code}"

    companion object {
        fun zero(currency: CurrencyUnit) = Money(0, currency)

        /** Rounds half-even to the currency's minor units. */
        fun of(amount: BigDecimal, currency: CurrencyUnit): Money =
            Money(amount.setScale(currency.fractionDigits, RoundingMode.HALF_EVEN).unscaledValue().longValueExact(), currency)

        fun of(amount: String, currency: CurrencyUnit): Money = of(BigDecimal(amount), currency)
    }
}

fun Iterable<Money>.sum(currency: CurrencyUnit): Money = fold(Money.zero(currency)) { acc, m -> acc + m }

/**
 * Re-expresses minor units when relabelling between currencies with different digits
 * (INR 2 → JPY 0 divides by 100, rounded half-even). The number shown to the user stays the same.
 */
fun rescaleMinor(minor: Long, fromDigits: Int, toDigits: Int): Long {
    if (fromDigits == toDigits) return minor
    return BigDecimal.valueOf(minor, fromDigits)
        .setScale(toDigits, RoundingMode.HALF_EVEN)
        .unscaledValue()
        .longValueExact()
}
