package com.notjedi.tally.core.model.ledger

import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LedgerModelTest {
    private val inr = CurrencyUnit.INR
    private val a = AccountId("a")
    private val b = AccountId("b")

    private fun draft(type: TransactionType, amount: String? = "100", from: AccountId? = a, to: AccountId? = null, cat: CategoryId? = CategoryId("c")) =
        TransactionDraft(
            type = type,
            amount = amount?.let { Money.of(it, inr) },
            accountId = from,
            toAccountId = to,
            categoryId = cat,
            occurredAt = Instant.EPOCH,
            zone = ZoneId.of("Asia/Kolkata"),
        )

    @Test
    fun `valid expense`() = assertTrue(draft(TransactionType.EXPENSE).validate().isEmpty())

    @Test
    fun `expense needs amount account category`() {
        assertEquals(
            listOf(DraftError.AmountMissing, DraftError.AccountMissing, DraftError.CategoryMissing),
            draft(TransactionType.EXPENSE, amount = null, from = null, cat = null).validate(),
        )
    }

    @Test
    fun `zero amount`() = assertEquals(listOf(DraftError.AmountNotPositive), draft(TransactionType.INCOME, amount = "0").validate())

    @Test
    fun `transfer rules`() {
        assertTrue(draft(TransactionType.TRANSFER, to = b, cat = null).validate().isEmpty())
        assertEquals(listOf(DraftError.ToAccountMissing), draft(TransactionType.TRANSFER, cat = null).validate())
        assertEquals(listOf(DraftError.SameAccount), draft(TransactionType.TRANSFER, to = a, cat = null).validate())
        assertEquals(
            listOf(DraftError.CounterpartyOnTransfer),
            draft(TransactionType.TRANSFER, to = b, cat = null).copy(counterpartyId = CounterpartyId("p")).validate(),
        )
    }

    @Test
    fun `month summary zero fills and projects`() {
        val period = Period.containing(LocalDate.parse("2026-11-10"), 1)
        val zero = Money.zero(inr)
        val s = MonthSummary.of(
            period,
            listOf(
                DayTotal(LocalDate.parse("2026-11-02"), Money.of("1000", inr), zero),
                DayTotal(LocalDate.parse("2026-11-05"), Money.of("500", inr), Money.of("90000", inr)),
            ),
            zero,
        )
        assertEquals(30, s.days.size)
        assertEquals(Money.of("1500", inr), s.spent)
        assertEquals(Money.of("88500", inr), s.net)
        assertEquals(Money.of("4500", inr), s.projectedSpend(LocalDate.parse("2026-11-10")))
        assertNull(s.projectedSpend(LocalDate.parse("2026-12-10")))
    }
}
