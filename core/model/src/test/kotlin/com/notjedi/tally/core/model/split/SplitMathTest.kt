package com.notjedi.tally.core.model.split

import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import kotlin.random.Random

class SplitMathTest {
    private val inr = CurrencyUnit.INR
    private val me = CounterpartyId("me")
    private val a = CounterpartyId("a")
    private val b = CounterpartyId("b")
    private val c = CounterpartyId("c")
    private fun rs(v: String) = Money.of(v, inr)

    private fun ok(r: SplitResolution) = (r as SplitResolution.Ok).shares.map { it.second.minor }

    @Test
    fun `equal 100 three ways gives the extra paisa to the payer`() =
        assertEquals(listOf(3334L, 3333L, 3333L), ok(SplitInput.Equal(listOf(me, a, b)).resolve(rs("100"), payer = me)))

    @Test
    fun `tie goes to the payer even if not first`() =
        assertEquals(listOf(3333L, 3334L, 3333L), ok(SplitInput.Equal(listOf(me, a, b)).resolve(rs("100"), payer = a)))

    @Test
    fun `equal 3840 four ways`() =
        assertEquals(listOf(96000L, 96000L, 96000L, 96000L), ok(SplitInput.Equal(listOf(me, a, b, c)).resolve(rs("3840"), me)))

    @Test
    fun `shares 2 to 1 to 1`() =
        assertEquals(listOf(5000L, 2500L, 2500L), ok(SplitInput.Shares(listOf(me to 2, a to 1, b to 1)).resolve(rs("100"), me)))

    @Test
    fun `percent must total 100`() {
        assertEquals(
            SplitResolution.Invalid(SplitError.PercentNot100(BigDecimal("90"))),
            SplitInput.Percent(listOf(me to BigDecimal("50"), a to BigDecimal("40"))).resolve(rs("100"), me),
        )
        assertEquals(listOf(3334L, 6666L), ok(SplitInput.Percent(listOf(me to BigDecimal("33.34"), a to BigDecimal("66.66"))).resolve(rs("100"), me)))
    }

    @Test
    fun `exact must add up`() {
        val r = SplitInput.Exact(listOf(me to rs("960"), a to rs("1140"), b to rs("960"))).resolve(rs("3840"), me)
        assertEquals(SplitResolution.Invalid(SplitError.ExactMismatch(rs("780"))), r)
        assertEquals(
            listOf(96000L, 114000L, 96000L, 78000L),
            ok(SplitInput.Exact(listOf(me to rs("960"), a to rs("1140"), b to rs("960"), c to rs("780"))).resolve(rs("3840"), me)),
        )
    }

    @Test
    fun `paying for one friend alone is a split, paying for yourself alone is not`() {
        assertEquals(listOf(50000L), ok(SplitInput.Equal(listOf(a)).resolve(rs("500"), me)))
        assertEquals(SplitResolution.Invalid(SplitError.NotASplit), SplitInput.Equal(listOf(me)).resolve(rs("500"), me))
    }

    @Test
    fun `duplicates and zero shares are rejected`() {
        assertEquals(SplitResolution.Invalid(SplitError.DuplicatePerson), SplitInput.Equal(listOf(me, a, a)).resolve(rs("1"), me))
        assertEquals(SplitResolution.Invalid(SplitError.NoShares), SplitInput.Shares(listOf(me to 0, a to 0)).resolve(rs("1"), me))
    }

    @Test
    fun `property - shares always sum to total, never negative, deterministic`() {
        val rnd = Random(42)
        val pool = (0 until 8).map { CounterpartyId("p$it") }
        repeat(2_000) {
            val people = pool.shuffled(rnd).take(rnd.nextInt(2, 8))
            val total = Money(rnd.nextLong(1, 10_000_000), inr)
            val payer = people[rnd.nextInt(people.size)]
            val inputs = listOf(
                SplitInput.Equal(people),
                SplitInput.Shares(people.map { it to rnd.nextInt(1, 10) }),
                SplitInput.Percent(percentsSummingTo100(people, rnd)),
            )
            inputs.forEach { input ->
                val first = ok(input.resolve(total, payer))
                assertEquals("sum for $input", total.minor, first.sum())
                assertTrue("non-negative for $input", first.all { it >= 0 })
                assertEquals("deterministic", first, ok(input.resolve(total, payer)))
            }
        }
    }

    private fun percentsSummingTo100(people: List<CounterpartyId>, rnd: Random): List<Pair<CounterpartyId, BigDecimal>> {
        val cuts = (1 until people.size).map { rnd.nextInt(1, 10_000) }.sorted()
        val bounds = listOf(0) + cuts + listOf(10_000)
        return people.mapIndexed { i, p -> p to BigDecimal(bounds[i + 1] - bounds[i]).movePointLeft(2) }
    }
}
