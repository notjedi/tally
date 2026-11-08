package com.notjedi.tally.core.testing

import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.Account
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountType
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.CategoryKind
import com.notjedi.tally.core.model.ledger.CategorySummary
import com.notjedi.tally.core.model.ledger.CounterpartySummary
import com.notjedi.tally.core.model.ledger.DayTotal
import com.notjedi.tally.core.model.ledger.MonthSummary
import com.notjedi.tally.core.model.ledger.SplitSummary
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.ledger.Transaction
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TransferDirection
import com.notjedi.tally.core.model.ledger.TransferId
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import java.time.LocalDate
import java.time.ZoneId

/** Realistic sample data shared by screenshot tests and previews. "Today" is Tue 24 Nov 2026. */
object SampleData {
    val inr = CurrencyUnit.INR
    val today: LocalDate = LocalDate.parse("2026-11-24")
    fun rs(v: String) = Money.of(v, inr)

    val hdfc = Account(AccountId("hdfc"), "HDFC Savings", AccountType.BANK, inr, rs("50000"), last4 = "4521", tone = ToneKey.Sky)
    val cash = Account(AccountId("cash"), "Cash", AccountType.CASH, inr, rs("0"), tone = ToneKey.Mint)
    val accounts = listOf(AccountWithBalance(hdfc, rs("84210.50")), AccountWithBalance(cash, rs("1860")))

    val food = Category(CategoryId("cat_food"), "Food & drink", CategoryKind.EXPENSE, "food", ToneKey.Sun)
    val transport = Category(CategoryId("cat_transport"), "Transport", CategoryKind.EXPENSE, "transport", ToneKey.Sky)
    val shopping = Category(CategoryId("cat_shopping"), "Shopping", CategoryKind.EXPENSE, "shopping", ToneKey.Tomato)
    val bills = Category(CategoryId("cat_bills"), "Bills & utilities", CategoryKind.EXPENSE, "bills", ToneKey.Sun)
    val groceries = Category(CategoryId("cat_groceries"), "Groceries", CategoryKind.EXPENSE, "groceries", ToneKey.Mint)
    val salary = Category(CategoryId("cat_salary"), "Salary", CategoryKind.INCOME, "salary", ToneKey.Mint)
    val expenseCategories = listOf(food, groceries, transport, shopping, bills)

    val toit = Counterparty(CounterpartyId("toit"), CounterpartyKind.MERCHANT, "Toit Brewpub", tone = ToneKey.Sun, defaultCategoryId = food.id)
    val arjun = Counterparty(CounterpartyId("arjun"), CounterpartyKind.PERSON, "Arjun K", tone = ToneKey.Sky)
    val zepto = Counterparty(CounterpartyId("zepto"), CounterpartyKind.MERCHANT, "Zepto", tone = ToneKey.Mint)
    val counterparties = listOf(toit, arjun, zepto)

    private fun Category.summary() = CategorySummary(id, name, icon, tone)
    private fun Counterparty.summary() = CounterpartySummary(id, name, kind, tone, photoPath)

    private fun txn(
        id: String, type: TransactionType, amount: String, date: LocalDate, hour: Int,
        account: Account? = hdfc, category: Category? = null, cp: Counterparty? = null, note: String? = null,
        direction: TransferDirection? = null, other: Account? = null, split: SplitSummary? = null,
    ) = TransactionItem(
        split = split,
        transaction = Transaction(
            id = TxnId(id), type = type, direction = direction, accountId = account?.id, amount = rs(amount),
            transferId = if (type == TransactionType.TRANSFER) TransferId("t-$id") else null,
            categoryId = category?.id, counterpartyId = cp?.id, note = note,
            occurredAt = date.atTime(hour, 10).atZone(ZoneId.of("Asia/Kolkata")).toInstant(), localDate = date,
        ),
        accountName = account?.name,
        otherAccountId = other?.id,
        otherAccountName = other?.name,
        category = category?.summary(),
        counterparty = cp?.summary(),
    )

    val items = listOf(
        txn("t1", TransactionType.EXPENSE, "3840", today, 21, category = food, cp = toit, note = "Friday night", split = SplitSummary(4, rs("960"), true, rs("2880"))),
        txn("t2", TransactionType.INCOME, "2400", today, 19, category = salary, cp = arjun),
        txn("t3", TransactionType.EXPENSE, "238", today, 9, category = transport),
        txn("t4", TransactionType.EXPENSE, "1186", today.minusDays(1), 20, category = groceries, cp = zepto),
        txn("t5", TransactionType.TRANSFER, "5000", today.minusDays(1), 12, direction = TransferDirection.OUT, other = cash),
        txn("t6", TransactionType.EXPENSE, "1420", today.minusDays(1), 8, category = bills),
        txn("t7", TransactionType.INCOME, "124000", today.minusDays(23), 9, category = salary),
    )

    val period: Period = Period.containing(today, 1)

    val summary: MonthSummary = run {
        val spentByDay = listOf(1200, 2400, 900, 1600, 3100, 450, 1300, 1800, 1000, 2500, 700, 2000, 1250, 2900, 1600, 800, 1450, 2350, 1000, 1900, 3300, 1350, 2606, 4078)
        val totals = spentByDay.mapIndexed { i, v ->
            val d = period.start.plusDays(i.toLong())
            DayTotal(d, rs(v.toString()), if (i == 0) rs("124000") else rs("0"), rs(listOf(0, 1400, 0, 0, 2200, 0, 0, 1000, 0, 0, 0, 1800, 0, 0, 0, 0, 800, 0, 0, 1600, 2600, 0, 0, 2880)[i].toString()))
        }
        MonthSummary.of(period, totals, Money.zero(inr))
    }

    val meera = Counterparty(CounterpartyId("meera"), CounterpartyKind.PERSON, "Meera Shah", tone = ToneKey.Sun)
    val rahul = Counterparty(CounterpartyId("rahul"), CounterpartyKind.PERSON, "Rahul V", tone = ToneKey.Mint)
    val me = Counterparty(CounterpartyId("me"), CounterpartyKind.PERSON, "Me", tone = ToneKey.Lilac, isSelf = true)
}
