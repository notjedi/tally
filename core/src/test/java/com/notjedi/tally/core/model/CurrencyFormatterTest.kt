package com.notjedi.tally.core.model

import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test

class CurrencyFormatterTest {

    @Test fun formatsInrWithTwoDecimalsAndSymbol() {
        val f = CurrencyFormatter("INR", Locale("en", "IN"))
        val formatted = f.format(Money(123456))
        // Assert the INR symbol is present
        assertThat(formatted).contains("₹")
        // Assert two decimal places (the fractional separator followed by exactly 2 digits at the end)
        assertThat(formatted).containsMatch("""\.\d{2}$""")
        // Assert major units are present (123456 minor = 1234.56 major)
        assertThat(formatted).containsMatch("1[,.]?2[,.]?3[,.]?4")
    }

    @Test fun jpyHasNoDecimals() {
        val f = CurrencyFormatter("JPY", Locale.JAPAN)
        val formatted = f.format(Money(1200))
        assertThat(formatted).contains("1,200")
        assertThat(formatted).doesNotContain(".")
    }

    @Test fun roundTripParse() {
        val f = CurrencyFormatter("USD", Locale.US)
        assertThat(f.parseToMinor("12.34")).isEqualTo(1234L)
    }

    @Test fun usdSymbolPresent() {
        val f = CurrencyFormatter("USD", Locale.US)
        val formatted = f.format(Money(1234))
        assertThat(formatted).contains("$")
        // 2 decimal digits
        assertThat(formatted).containsMatch("""\.\d{2}$""")
    }

    @Test fun jpyFractionDigitsIsZero() {
        val f = CurrencyFormatter("JPY", Locale.JAPAN)
        assertThat(f.fractionDigits).isEqualTo(0)
    }

    @Test fun inrFractionDigitsIsTwo() {
        val f = CurrencyFormatter("INR", Locale("en", "IN"))
        assertThat(f.fractionDigits).isEqualTo(2)
    }

    // Bug #2 regression tests: parseToMinor float rounding
    @Test fun parseLargeInrRetainsAllPaise() {
        // 123456789.99 INR = 12345678999 paise; float multiply would lose the last cent
        val f = CurrencyFormatter("INR", Locale("en", "IN"))
        assertThat(f.parseToMinor("123456789.99")).isEqualTo(12_345_678_999L)
    }

    @Test fun parseUsdHalfDollar() {
        val f = CurrencyFormatter("USD", Locale.US)
        assertThat(f.parseToMinor("12.5")).isEqualTo(1250L)
    }

    @Test fun parseJpyWholeUnits() {
        val f = CurrencyFormatter("JPY", Locale.JAPAN)
        assertThat(f.parseToMinor("1200")).isEqualTo(1200L)
    }

    @Test fun parseNegativeInr() {
        val f = CurrencyFormatter("INR", Locale("en", "IN"))
        assertThat(f.parseToMinor("-50.25")).isEqualTo(-5025L)
    }

    @Test fun parseTooManyFractionDigitsTruncates() {
        // "0.005" with 2 fraction digits -> truncate to "0.00" -> 0
        val f = CurrencyFormatter("INR", Locale("en", "IN"))
        assertThat(f.parseToMinor("0.005")).isEqualTo(0L)
    }

    @Test fun parseMissingFractionDigitsPadsWithZeros() {
        // "5" with 2 fraction digits -> 500
        val f = CurrencyFormatter("INR", Locale("en", "IN"))
        assertThat(f.parseToMinor("5")).isEqualTo(500L)
    }
}
