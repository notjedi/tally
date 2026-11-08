package com.notjedi.tally.core.data.format

import android.icu.text.CompactDecimalFormat
import android.icu.text.NumberFormat
import android.icu.util.Currency
import com.notjedi.tally.core.model.money.Money
import java.util.Locale
import javax.inject.Inject

enum class MoneyStyle {
    /** Always the currency's decimals: ₹38,420.50, ₹3,840.00 */
    Full,

    /** Decimals only when there are paise: ₹3,840 or ₹3,840.50 */
    Auto,

    /** ₹49.6K, ₹1.2L (Indian units for INR) */
    Compact,
}

enum class SignStyle {
    /** −₹3,840 for negatives, nothing for positives. */
    Auto,

    /** Always a sign: +₹2,400 / −₹3,840 (lists). */
    Always,

    /** Never a sign (transfer rows, totals described in words). */
    Never,
}

/**
 * Formats money with android.icu (API 24+), which knows Indian grouping (₹1,24,000) — java.text doesn't.
 * Uses the real minus sign (U+2212), matching the designs.
 */
class MoneyFormatter @Inject constructor() {

    fun format(money: Money, style: MoneyStyle = MoneyStyle.Auto, sign: SignStyle = SignStyle.Auto): String {
        val code = money.currency.code.value
        val abs = money.abs().toBigDecimal()
        val body = when (style) {
            MoneyStyle.Compact -> symbol(code) + compact(code).format(abs)
            else -> currencyFormat(code, fractionDigits(money, style)).format(abs)
        }
        val prefix = when {
            sign == SignStyle.Never || money.isZero -> ""
            money.isNegative -> MINUS
            sign == SignStyle.Always -> "+"
            else -> ""
        }
        return prefix + body
    }

    /** "3,840" without the symbol — for the keypad display where ₹ is drawn separately. */
    fun formatNumber(money: Money): String {
        val nf = NumberFormat.getNumberInstance(localeFor(money.currency.code.value))
        val digits = fractionDigits(money, MoneyStyle.Auto)
        nf.minimumFractionDigits = digits
        nf.maximumFractionDigits = digits
        return nf.format(money.abs().toBigDecimal())
    }

    /** Currency symbol in the right locale: ₹, $, ¥ … */
    fun symbol(code: String): String = Currency.getInstance(code).getSymbol(localeFor(code))

    private fun fractionDigits(money: Money, style: MoneyStyle): Int = when (style) {
        MoneyStyle.Full -> money.currency.fractionDigits
        else -> if (money.minor % pow10(money.currency.fractionDigits) == 0L) 0 else money.currency.fractionDigits
    }

    private fun currencyFormat(code: String, digits: Int): NumberFormat =
        NumberFormat.getCurrencyInstance(localeFor(code)).apply {
            currency = Currency.getInstance(code)
            minimumFractionDigits = digits
            maximumFractionDigits = digits
        }

    private fun compact(code: String): CompactDecimalFormat =
        CompactDecimalFormat.getInstance(localeFor(code), CompactDecimalFormat.CompactStyle.SHORT).apply {
            maximumSignificantDigits = 3
        }

    private fun localeFor(code: String): Locale = if (code == "INR") INDIA else Locale.getDefault()

    private fun pow10(n: Int): Long = (1..n).fold(1L) { acc, _ -> acc * 10 }

    companion object {
        const val MINUS = "−"
        private val INDIA: Locale = Locale.Builder().setLanguage("en").setRegion("IN").build()
    }
}
