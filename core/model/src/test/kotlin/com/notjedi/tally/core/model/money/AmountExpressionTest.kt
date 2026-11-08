package com.notjedi.tally.core.model.money

import com.notjedi.tally.core.model.money.AmountResult.Reason
import org.junit.Assert.assertEquals
import org.junit.Test

class AmountExpressionTest {
    private val inr = CurrencyUnit.INR

    private fun type(keys: String, currency: CurrencyUnit = inr): AmountExpression =
        keys.fold(AmountExpression.empty(currency)) { e, c ->
            e.input(
                when (c) {
                    in '0'..'9' -> ExpressionKey.Digit(c - '0')
                    '.' -> ExpressionKey.Dot
                    '+' -> ExpressionKey.Op(Operator.Plus)
                    '-' -> ExpressionKey.Op(Operator.Minus)
                    'x' -> ExpressionKey.Op(Operator.Times)
                    '<' -> ExpressionKey.Backspace
                    else -> error("bad key $c")
                },
            )
        }

    private fun minor(keys: String) = (type(keys).evaluate(inr) as AmountResult.Valid).money.minor

    @Test fun `plain number`() = assertEquals(384000L, minor("3840"))

    @Test fun `times binds tighter`() = assertEquals(40500L, minor("120x3+45"))

    @Test fun `left to right minus`() = assertEquals(500L, minor("10-3-2"))

    @Test fun `decimals`() = assertEquals(1050L, minor("10.5"))

    @Test fun `decimal times rounds half even`() = assertEquals(2L, minor("0.05x0.5")) // 2.5 paise → 2

    @Test
    fun `max two decimals while typing`() = assertEquals("1.23", type("1.234").text)

    @Test
    fun `leading dot becomes zero dot`() = assertEquals("0.5", type(".5").text)

    @Test
    fun `one dot per number`() = assertEquals("1.5+2.5", type("1..5+2.5.").text)

    @Test
    fun `operator replaces operator`() = assertEquals("5×", type("5+x").text)

    @Test
    fun `operator cannot start`() = assertEquals("", type("+").text)

    @Test
    fun `no leading zeros`() = assertEquals("5", type("05").text)

    @Test
    fun `trailing operator is ignored when evaluating`() = assertEquals(500L, minor("5+"))

    @Test
    fun `backspace`() = assertEquals("12", type("123<").text)

    @Test
    fun `zero decimals currency rejects dot`() = assertEquals("15", type("1.5", CurrencyUnit.of("JPY")).text)

    @Test
    fun `empty`() = assertEquals(AmountResult.Empty, type("").evaluate(inr))

    @Test
    fun `not positive`() = assertEquals(AmountResult.Invalid(Reason.NotPositive), type("5-9").evaluate(inr))

    @Test
    fun `too large`() = assertEquals(AmountResult.Invalid(Reason.TooLarge), type("99999999x99999999").evaluate(inr))

    @Test
    fun `prefill from money`() {
        assertEquals("3840", AmountExpression.of(Money.of("3840.00", inr)).text)
        assertEquals("3840.5", AmountExpression.of(Money.of("3840.50", inr)).text)
    }
}
