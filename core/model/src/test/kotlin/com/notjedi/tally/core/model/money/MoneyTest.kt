package com.notjedi.tally.core.model.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {
    private val inr = CurrencyUnit.INR
    private val jpy = CurrencyUnit.of("JPY")
    private val usd = CurrencyUnit.of("USD")

    @Test
    fun `fraction digits come from ISO table`() {
        assertEquals(2, inr.fractionDigits)
        assertEquals(0, jpy.fractionDigits)
    }

    @Test
    fun `arithmetic stays in minor units`() {
        val a = Money.of("3840.50", inr)
        val b = Money.of("0.25", inr)
        assertEquals(384050L, a.minor)
        assertEquals(384075L, (a + b).minor)
        assertEquals(384025L, (a - b).minor)
        assertEquals(-384050L, (-a).minor)
    }

    @Test
    fun `of rounds half even`() {
        assertEquals(2L, Money.of("0.025", inr).minor)
        assertEquals(4L, Money.of("0.035", inr).minor)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `mixing currencies throws`() {
        Money.of("1", inr) + Money.of("1", usd)
    }

    @Test
    fun `rescale between digit counts`() {
        assertEquals(1250L, rescaleMinor(125000, 2, 0))   // ₹1,250.00 → ¥1,250
        assertEquals(12L, rescaleMinor(1250, 2, 0))       // ₹12.50 → ¥12 (half-even)
        assertEquals(14L, rescaleMinor(1350, 2, 0))       // ₹13.50 → ¥14 (half-even)
        assertEquals(125000L, rescaleMinor(1250, 0, 2))
        assertEquals(777L, rescaleMinor(777, 2, 2))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `currency code must be ISO`() {
        CurrencyCode("inr")
    }
}
