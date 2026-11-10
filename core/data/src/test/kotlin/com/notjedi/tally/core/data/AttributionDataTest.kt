package com.notjedi.tally.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.notjedi.tally.core.data.repository.DefaultAccountRepository
import com.notjedi.tally.core.data.repository.DefaultCounterpartyRepository
import com.notjedi.tally.core.data.repository.DefaultSettingsRepository
import com.notjedi.tally.core.data.repository.DefaultTransactionRepository
import com.notjedi.tally.core.data.repository.SaveResult
import com.notjedi.tally.core.data.split.AttributeResult
import com.notjedi.tally.core.data.split.DefaultAttributionRepository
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
import com.notjedi.tally.core.model.split.AttributionError
import com.notjedi.tally.core.model.split.AttributionState
import com.notjedi.tally.core.model.split.Pick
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
class AttributionDataTest {
    @get:Rule val tmp = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = Clock.fixed(Instant.parse("2026-11-24T15:00:00Z"), zone)
    private val inr = CurrencyUnit.INR
    private fun rs(v: String) = Money.of(v, inr)

    private lateinit var db: TallyDatabase
    private lateinit var txns: DefaultTransactionRepository
    private lateinit var splits: DefaultSplitRepository
    private lateinit var settle: SettleUp
    private lateinit var attr: DefaultAttributionRepository
    private var hdfc = AccountId("")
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
        attr = DefaultAttributionRepository(db.attributionDao(), db.splitDao(), db.txnDao(), db.counterpartyDao(), settings, tx, clock)
        hdfc = accounts.save(
            com.notjedi.tally.core.model.ledger.Account(
                AccountId.new(), "HDFC", com.notjedi.tally.core.model.ledger.AccountType.BANK, inr, rs("0"),
            ),
        )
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

    private suspend fun income(amount: String, from: CounterpartyId, day: Int = 24): TxnId =
        (txns.save(
            TransactionDraft(
                type = TransactionType.INCOME, amount = rs(amount), accountId = cash, counterpartyId = from,
                categoryId = CategoryId("cat_other_in"),
                occurredAt = LocalDate.of(2026, 11, day).atTime(21, 0).atZone(zone).toInstant(), zone = zone,
            ),
        ) as SaveResult.Saved).id

    /** Goa ₹2,520 and Toit ₹2,280 you paid, half each with Arjun → he owes ₹1,260 + ₹1,140. */
    private suspend fun twoSplits(): Pair<String, String> {
        splits.save(expense("2520", day = 10), SplitInput.Equal(listOf(me, arjun)), me, null)
        splits.save(expense("2280", day = 20), SplitInput.Equal(listOf(me, arjun)), me, null)
        val p = attr.plan(income("1", arjun, day = 1))!!
        return p.shares[0].shareId to p.shares[1].shareId
    }

    @Test
    fun `money that pays back two splits isn't income`() = runTest {
        val (goa, toit) = twoSplits()
        val credit = income("2400", arjun)
        assertTrue(attr.shouldAsk(credit))
        val plan = attr.plan(credit)!!
        assertEquals(listOf(rs("1260"), rs("1140")), plan.shares.map { it.left })
        assertTrue(plan.existing.isEmpty()) // nothing is picked for you

        val r = attr.attribute(credit, listOf(Pick(goa, 126_000), Pick(toit, 114_000))) as AttributeResult.Saved
        assertEquals(rs("0"), r.leftover)
        assertEquals(rs("1"), month().income) // only the ₹1 probe from twoSplits counts
        assertEquals(rs("0"), balance(arjun))
        assertEquals(AttributionState.DONE, attr.plan(credit)!!.state)
        assertEquals(2, attr.paidBy(credit).first().size)
        assertTrue(attr.queue().first().none { it.txnId == credit })
    }

    @Test
    fun `partly attributed - only the rest counts as income`() = runTest {
        val (goa, _) = twoSplits()
        val credit = income("3000", arjun)
        attr.attribute(credit, listOf(Pick(goa, 126_000)))
        assertEquals(rs("1") + rs("1740"), month().income)
    }

    @Test
    fun `picks are checked against the money and each share`() = runTest {
        val (goa, toit) = twoSplits()
        val credit = income("1000", arjun)
        assertEquals(AttributeResult.Invalid(AttributionError.Over(26_000)), attr.attribute(credit, listOf(Pick(goa, 126_000))))
        assertEquals(AttributeResult.Invalid(AttributionError.ShareOver(toit)), attr.attribute(income("5000", arjun), listOf(Pick(toit, 200_000))))
        // A share Arjun doesn't owe (Meera's) isn't on the list for him.
        splits.save(expense("200"), SplitInput.Equal(listOf(me, meera)), me, null)
        val meeraShare = attr.plan(income("1", meera))!!.shares.single().shareId
        assertTrue(attr.attribute(credit, listOf(Pick(meeraShare, 10_000))) is AttributeResult.Invalid)
    }

    @Test
    fun `paying back someone you owe isn't spend twice`() = runTest {
        splits.save(expense("600"), SplitInput.Equal(listOf(me, arjun)), arjun, null) // you owe ₹300
        val spent = month().spent
        val pay = (txns.save(
            TransactionDraft(
                type = TransactionType.EXPENSE, amount = rs("300"), accountId = cash, counterpartyId = arjun, categoryId = CategoryId("cat_food"),
                occurredAt = LocalDate.of(2026, 11, 24).atTime(22, 0).atZone(zone).toInstant(), zone = zone,
            ),
        ) as SaveResult.Saved).id
        assertTrue(attr.shouldAsk(pay))
        assertEquals(listOf(pay), attr.queue().first().map { it.txnId })
        val share = attr.plan(pay)!!.shares.single()
        attr.attribute(pay, listOf(Pick(share.shareId, share.left.minor)))
        assertEquals(spent, month().spent)
        assertEquals(rs("0"), balance(arjun))
    }

    @Test
    fun `editing the amount down trims, changing the type unlinks`() = runTest {
        val (goa, toit) = twoSplits()
        val credit = income("2400", arjun)
        attr.attribute(credit, listOf(Pick(goa, 126_000), Pick(toit, 114_000)))
        val draft = txns.draftFor(credit)!!
        txns.save(draft.copy(amount = rs("2000")))
        assertEquals(rs("400"), balance(arjun))
        assertEquals(AttributionState.DONE, attr.plan(credit)!!.state)

        txns.save(txns.draftFor(credit)!!.copy(type = TransactionType.EXPENSE, categoryId = CategoryId("cat_food")))
        assertEquals(rs("2400"), balance(arjun))
        assertNull(attr.plan(credit)!!.state)
    }

    @Test
    fun `dismiss and undo move it out of and back into the queue`() = runTest {
        twoSplits()
        val credit = income("500", arjun)
        assertTrue(attr.queue().first().any { it.txnId == credit })
        attr.dismiss(credit)
        assertTrue(attr.queue().first().none { it.txnId == credit })
        assertTrue(!attr.shouldAsk(credit))
        attr.undo(credit)
        assertTrue(attr.queue().first().any { it.txnId == credit })
        attr.markRefund(credit)
        assertEquals("cat_refund", db.txnDao().byId(credit.value)!!.categoryId)
    }

    @Test
    fun `transfer chip turns it into a transfer between your accounts`() = runTest {
        twoSplits()
        val credit = income("500", arjun)
        val before = month().income
        assertTrue(attr.toTransfer(credit, hdfc))
        assertEquals(before - rs("500"), month().income)
        val legs = db.txnDao().byTransferId(db.txnDao().byId(credit.value)!!.transferId!!)
        assertEquals(setOf("IN", "OUT"), legs.map { it.direction }.toSet())
    }

    @Test
    fun `deleting attributed money and undoing brings the link back`() = runTest {
        val (goa, _) = twoSplits()
        val credit = income("1260", arjun)
        attr.attribute(credit, listOf(Pick(goa, 126_000)))
        val deleted = txns.delete(credit)!!
        assertEquals(rs("2400"), balance(arjun))
        txns.restore(deleted)
        assertEquals(rs("1140"), balance(arjun))
    }

    @Test
    fun `pending with a person lists both ways and unattributed money`() = runTest {
        twoSplits()
        splits.save(expense("600"), SplitInput.Equal(listOf(me, arjun)), arjun, null)
        val p = attr.pending(arjun).first()!!
        assertEquals(2, p.theyOwe.size)
        assertEquals(1, p.youOwe.size)
        assertEquals(rs("2400") - rs("300"), p.net)
        assertEquals(1, p.unattributed.size) // the ₹1 probe
    }
}
