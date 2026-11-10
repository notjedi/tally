package com.notjedi.tally.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.notjedi.tally.core.data.repository.DefaultAccountRepository
import com.notjedi.tally.core.data.repository.DefaultCounterpartyRepository
import com.notjedi.tally.core.data.repository.DefaultSettingsRepository
import com.notjedi.tally.core.data.repository.DefaultTransactionRepository
import com.notjedi.tally.core.data.repository.SaveResult
import com.notjedi.tally.core.data.split.DefaultSplitRepository
import com.notjedi.tally.core.data.split.SettleResult
import com.notjedi.tally.core.data.split.SettleUp
import com.notjedi.tally.core.data.split.SplitSaveResult
import com.notjedi.tally.core.data.usecase.SeedDefaults
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.TallyDatabase
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.TransactionDraft
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import com.notjedi.tally.core.model.split.SplitInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SplitsDataTest {
    @get:Rule val tmp = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = Clock.fixed(Instant.parse("2026-11-24T15:00:00Z"), zone)
    private val inr = CurrencyUnit.INR
    private fun rs(v: String) = Money.of(v, inr)

    private lateinit var db: TallyDatabase
    private lateinit var txns: DefaultTransactionRepository
    private lateinit var splits: DefaultSplitRepository
    private lateinit var settle: SettleUp
    private lateinit var accounts: DefaultAccountRepository
    private var me = CounterpartyId("")
    private var arjun = CounterpartyId("")
    private var meera = CounterpartyId("")
    private var cash = AccountId("")

    @Before
    fun setUp() = runTest {
        db = TallyDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        val tx = DatabaseTransactionRunner(db)
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { tmp.newFile("p.preferences_pb") }
        val settings = DefaultSettingsRepository(db.settingsDao(), store, clock)
        accounts = DefaultAccountRepository(db.accountDao(), db.settingsDao(), tx, clock)
        val people = DefaultCounterpartyRepository(db.counterpartyDao(), tx, clock)
        txns = DefaultTransactionRepository(db.txnDao(), db.splitDao(), db.attributionDao(), db.accountDao(), db.categoryDao(), settings, tx, clock)
        splits = DefaultSplitRepository(db.splitDao(), db.txnDao(), db.groupDao(), db.counterpartyDao(), db.settingsDao(), settings, tx, clock)
        settle = SettleUp(db.splitDao(), db.txnDao(), db.settingsDao(), tx, clock)
        SeedDefaults(db.settingsDao(), db.accountDao(), db.categoryDao(), db.counterpartyDao(), tx, clock)(Locale("en", "IN"))
        me = splits.selfId()
        cash = settings.current().defaultAccountId!!
        arjun = people.create("Arjun", CounterpartyKind.PERSON)
        meera = people.create("Meera", CounterpartyKind.PERSON)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun expense(amount: String, day: Int = 24): TxnId {
        val r = txns.save(
            TransactionDraft(
                type = TransactionType.EXPENSE, amount = rs(amount), accountId = cash, categoryId = CategoryId("cat_food"),
                occurredAt = LocalDate.of(2026, 11, day).atTime(20, 0).atZone(zone).toInstant(), zone = zone,
            ),
        ) as SaveResult.Saved
        return r.id
    }

    private suspend fun month() = txns.summary(Period.containing(LocalDate.of(2026, 11, 24), 1)).first()
    private suspend fun balance(p: CounterpartyId) = splits.balances().first().firstOrNull { it.person.id == p }?.balance
    private suspend fun cashBalance() = accounts.observeAll().first().first { it.account.id == cash }.balance

    @Test
    fun `split you paid counts only your share and fronts the rest`() = runTest {
        val id = expense("300")
        assertEquals(SplitSaveResult.Saved(0), splits.save(id, SplitInput.Equal(listOf(me, arjun, meera)), me, null))
        val m = month()
        assertEquals(rs("100"), m.spent)
        assertEquals(rs("200"), m.fronted)
        assertEquals(rs("100"), balance(arjun))
        assertEquals(rs("-300"), cashBalance()) // the full bill left your account
        val row = txns.recent(5).first().single()
        assertEquals(3, row.split!!.people)
        assertEquals(rs("100"), row.split!!.myShare)
        assertEquals(rs("200"), row.split!!.open)
    }

    @Test
    fun `someone else paid - no account, your share is still spend, you owe them`() = runTest {
        val id = expense("600")
        splits.save(id, SplitInput.Equal(listOf(me, arjun)), arjun, null)
        assertNull(db.txnDao().byId(id.value)!!.accountId)
        assertEquals(rs("0"), cashBalance())
        assertEquals(rs("300"), month().spent)
        assertEquals(rs("-300"), balance(arjun))
        assertTrue(txns.draftFor(id)!!.paidByOther)
    }

    @Test
    fun `settle up pays oldest first and keeps spend unchanged`() = runTest {
        splits.save(expense("200", day = 10), SplitInput.Equal(listOf(me, arjun)), me, null) // Arjun owes 100
        splits.save(expense("400", day = 20), SplitInput.Equal(listOf(me, arjun)), me, null) // Arjun owes 200
        val spentBefore = month().spent
        val r = settle(arjun, rs("150"), theyPay = true, account = cash, date = LocalDate.of(2026, 11, 24)) as SettleResult.Settled
        assertEquals(rs("150"), r.allocated)
        assertEquals(rs("150"), balance(arjun))
        assertEquals(spentBefore, month().spent) // settlements are never spend or income
        assertEquals(rs("-600") + rs("150"), cashBalance())
        val oldest = db.splitDao().openShares(arjun.value, theyOwe = true)
        assertEquals(listOf(15_000L), oldest.map { it.amountMinor }) // first split fully paid, second has 150 left
    }

    @Test
    fun `write-off clears without money moving`() = runTest {
        splits.save(expense("200"), SplitInput.Equal(listOf(me, meera)), me, null)
        settle.writeOff(meera, theyOwe = true, currency = inr)
        assertEquals(rs("0"), balance(meera))
        assertEquals(rs("-200"), cashBalance())
    }

    @Test
    fun `editing the amount re-divides the split and keeps settlements`() = runTest {
        val id = expense("300")
        splits.save(id, SplitInput.Equal(listOf(me, arjun, meera)), me, null)
        settle(arjun, rs("100"), theyPay = true, account = cash, date = LocalDate.of(2026, 11, 24))
        txns.save(txns.draftFor(id)!!.copy(amount = rs("600")))
        val d = splits.observe(id).first()!!
        assertEquals(listOf(rs("200"), rs("200"), rs("200")), d.shares.map { it.amount })
        assertEquals(rs("100"), d.shares.first { it.person.id == arjun }.settled)
        assertEquals(rs("200"), month().spent)
    }

    @Test
    fun `exact split rescales in proportion when the amount changes`() = runTest {
        val id = expense("400")
        splits.save(id, SplitInput.Exact(listOf(me to rs("100"), arjun to rs("300"))), me, null)
        txns.save(txns.draftFor(id)!!.copy(amount = rs("800")))
        assertEquals(listOf(rs("200"), rs("600")), splits.observe(id).first()!!.shares.map { it.amount })
    }

    @Test
    fun `undo brings back the split and its settlements`() = runTest {
        val id = expense("300")
        splits.save(id, SplitInput.Equal(listOf(me, arjun, meera)), me, null)
        val pay = (settle(arjun, rs("100"), theyPay = true, account = cash, date = LocalDate.of(2026, 11, 24)) as SettleResult.Settled).payment!!
        val deleted = txns.delete(id)!!
        assertEquals(0, db.splitDao().count())
        txns.restore(deleted)
        assertEquals(rs("0"), balance(arjun))
        // Deleting the payment re-opens what it paid; Undo settles it again.
        val deletedPay = txns.delete(pay)!!
        assertEquals(rs("100"), balance(arjun))
        txns.restore(deletedPay)
        assertEquals(rs("0"), balance(arjun))
        assertEquals(pay, splits.observe(id).first()!!.shares.first { it.person.id == arjun }.lastPayment)
    }

    @Test
    fun `removing a split keeps the settlement transaction`() = runTest {
        val id = expense("300")
        splits.save(id, SplitInput.Equal(listOf(me, arjun, meera)), me, null)
        val pay = (settle(arjun, rs("100"), theyPay = true, account = cash, date = LocalDate.of(2026, 11, 24)) as SettleResult.Settled).payment!!
        splits.remove(id)
        assertEquals(rs("300"), month().spent)
        assertTrue(db.txnDao().byId(pay.value) != null)
    }

    @Test
    fun `income cannot be split`() = runTest {
        val r = txns.save(
            TransactionDraft(type = TransactionType.INCOME, amount = rs("100"), accountId = cash, categoryId = CategoryId("cat_salary"), occurredAt = clock.instant(), zone = zone),
        ) as SaveResult.Saved
        assertEquals(SplitSaveResult.NotAnExpense, splits.save(r.id, SplitInput.Equal(listOf(me, arjun)), me, null))
    }
}
