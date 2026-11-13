package com.notjedi.tally.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.notjedi.tally.core.data.format.MoneyFormatter
import com.notjedi.tally.core.data.format.MoneyStyle
import com.notjedi.tally.core.data.format.SignStyle
import com.notjedi.tally.core.data.repository.AliasResult
import com.notjedi.tally.core.data.repository.DefaultAccountRepository
import com.notjedi.tally.core.data.repository.DefaultCounterpartyRepository
import com.notjedi.tally.core.data.repository.DefaultSettingsRepository
import com.notjedi.tally.core.data.repository.DefaultTransactionRepository
import com.notjedi.tally.core.data.repository.SaveResult
import com.notjedi.tally.core.data.usecase.ChangeBaseCurrency
import com.notjedi.tally.core.data.usecase.MergeCounterparties
import com.notjedi.tally.core.data.usecase.SeedDefaults
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.TallyDatabase
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.Account
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountType
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.DraftError
import com.notjedi.tally.core.model.ledger.TransactionDraft
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.period.Period
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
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
class DataLayerTest {
    @get:Rule val tmp = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Kolkata")
    private val clock = Clock.fixed(Instant.parse("2026-11-24T15:00:00Z"), zone)
    private val inr = CurrencyUnit.INR
    private lateinit var db: TallyDatabase
    private lateinit var settings: DefaultSettingsRepository
    private lateinit var accounts: DefaultAccountRepository
    private lateinit var people: DefaultCounterpartyRepository
    private lateinit var txns: DefaultTransactionRepository
    private lateinit var tx: DatabaseTransactionRunner
    private var hdfc = AccountId("")
    private var cash = AccountId("")

    @Before
    fun setUp() = runTest {
        db = TallyDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        tx = DatabaseTransactionRunner(db)
        val store = PreferenceDataStoreFactory.create(scope = TestScope(), produceFile = { tmp.newFile("prefs.preferences_pb") })
        settings = DefaultSettingsRepository(db.settingsDao(), store, clock)
        accounts = DefaultAccountRepository(db.accountDao(), db.settingsDao(), tx, clock)
        people = DefaultCounterpartyRepository(db.counterpartyDao(), tx, clock)
        txns = DefaultTransactionRepository(db.txnDao(), db.splitDao(), db.attributionDao(), db.accountDao(), db.categoryDao(), settings, tx, clock)

        SeedDefaults(db.settingsDao(), db.accountDao(), db.categoryDao(), db.counterpartyDao(), tx, clock)(Locale("en", "IN"))
        cash = settings.current().defaultAccountId!!
        hdfc = accounts.save(Account(AccountId.new(), "HDFC", AccountType.BANK, inr, Money.of("10000", inr), last4 = "4521"))
    }

    @After
    fun tearDown() = db.close()

    private fun draft(type: TransactionType, amount: String, from: AccountId = hdfc, to: AccountId? = null, cat: String? = "cat_food") =
        TransactionDraft(
            type = type,
            amount = Money.of(amount, inr),
            accountId = from,
            toAccountId = to,
            categoryId = cat?.let(::CategoryId),
            occurredAt = clock.instant(),
            zone = zone,
        )

    private suspend fun balances() = accounts.observeAll().first().associate { it.account.id to it.balance }

    @Test
    fun `seed is idempotent and creates defaults`() = runTest {
        SeedDefaults(db.settingsDao(), db.accountDao(), db.categoryDao(), db.counterpartyDao(), tx, clock)()
        assertEquals(SeedDefaults.ALL_DEFAULTS.size, db.categoryDao().count())
        assertEquals(2, db.accountDao().count())
        assertEquals("INR", settings.current().baseCurrency.code.value)
        assertTrue(db.counterpartyDao().self()!!.isSelf)
    }

    @Test
    fun `a default category added in an update reaches existing installs`() = runTest {
        // An install from before Investments existed.
        val old = db.categoryDao().byId("cat_investments")!!
        db.categoryDao().upsert(old.copy(id = "cat_tmp"))
        db.query(androidx.sqlite.db.SimpleSQLiteQuery("DELETE FROM category WHERE id = 'cat_investments'")).close()
        SeedDefaults(db.settingsDao(), db.accountDao(), db.categoryDao(), db.counterpartyDao(), tx, clock)()
        assertEquals("Investments", db.categoryDao().byId("cat_investments")!!.name)
    }

    @Test
    fun `expense shows up with names and moves the balance`() = runTest {
        val toit = people.create("Toit Brewpub", CounterpartyKind.MERCHANT)
        val saved = txns.save(draft(TransactionType.EXPENSE, "3840").copy(counterpartyId = toit)) as SaveResult.Saved
        val item = txns.recent(5).first().single()
        assertEquals(saved.id, item.id)
        assertEquals("Toit Brewpub", item.title)
        assertEquals("Food & drink", item.category!!.name)
        assertEquals(Money.of("6160", inr), balances()[hdfc])
    }

    @Test
    fun `wrong category kind is rejected`() = runTest {
        val r = txns.save(draft(TransactionType.INCOME, "100", cat = "cat_food"))
        assertEquals(SaveResult.Invalid(listOf(DraftError.CategoryWrongKind)), r)
    }

    @Test
    fun `transfer writes two legs, edits both, deletes both, undo restores both`() = runTest {
        val saved = txns.save(draft(TransactionType.TRANSFER, "2000", to = cash, cat = null)) as SaveResult.Saved
        assertEquals(Money.of("8000", inr), balances()[hdfc])
        assertEquals(Money.of("2000", inr), balances()[cash])
        assertEquals(2, db.txnDao().count())
        assertEquals("HDFC → Cash", txns.recent(5).first().single().title)

        val edit = txns.draftFor(saved.id)!!.copy(amount = Money.of("500", inr))
        txns.save(edit)
        assertEquals(Money.of("9500", inr), balances()[hdfc])
        assertEquals(Money.of("500", inr), balances()[cash])
        assertEquals(2, db.txnDao().count())

        val deleted = txns.delete(saved.id)!!
        assertEquals(0, db.txnDao().count())
        txns.restore(deleted)
        assertEquals(2, db.txnDao().count())
        assertEquals(Money.of("500", inr), balances()[cash])
    }

    @Test
    fun `editing an expense into a transfer replaces the row`() = runTest {
        val saved = txns.save(draft(TransactionType.EXPENSE, "100")) as SaveResult.Saved
        txns.save(draft(TransactionType.TRANSFER, "100", to = cash, cat = null).copy(editing = saved.id))
        assertEquals(2, db.txnDao().count())
        assertEquals(saved.id.value, db.txnDao().byId(saved.id.value)!!.id)
    }

    @Test
    fun `month summary ignores transfers`() = runTest {
        txns.save(draft(TransactionType.EXPENSE, "300"))
        txns.save(draft(TransactionType.INCOME, "1000", cat = "cat_salary"))
        txns.save(draft(TransactionType.TRANSFER, "999", to = cash, cat = null))
        val s = txns.summary(Period.containing(LocalDate.now(clock), 1)).first()
        assertEquals(Money.of("300", inr), s.spent)
        assertEquals(Money.of("1000", inr), s.income)
        assertEquals(30, s.days.size)
    }

    @Test
    fun `aliases are unique across counterparties`() = runTest {
        val arjun = people.create("Arjun K", CounterpartyKind.PERSON)
        val meera = people.create("Meera", CounterpartyKind.PERSON)
        assertTrue(people.addAlias(arjun, AliasKind.UPI, "Arjun.K@OKHDFC") is AliasResult.Added)
        assertEquals(AliasResult.AlreadyTheirs, people.addAlias(arjun, AliasKind.UPI, "arjun.k@okhdfc"))
        val other = people.addAlias(meera, AliasKind.UPI, "arjun.k@okhdfc") as AliasResult.BelongsToOther
        assertEquals("Arjun K", other.owner.name)
        assertEquals(AliasResult.Invalid, people.addAlias(meera, AliasKind.PHONE, "123"))
        assertEquals(listOf(arjun), people.search("okhdfc").first().map { it.id })
    }

    @Test
    fun `merge moves transactions and aliases`() = runTest {
        val a = people.create("Arjun", CounterpartyKind.PERSON)
        val b = people.create("Arjun K", CounterpartyKind.PERSON)
        people.addAlias(b, AliasKind.PHONE, "98450 12345")
        txns.save(draft(TransactionType.EXPENSE, "100").copy(counterpartyId = b))
        MergeCounterparties(db.counterpartyDao(), db.txnDao(), tx, clock)(keep = a, remove = b)
        assertNull(people.get(b))
        assertEquals(listOf("+919845012345"), people.observe(a).first()!!.aliases.map { it.value })
        assertEquals(a, txns.recent(1).first().single().counterparty!!.id)
    }

    @Test
    fun `base currency relabel rescales digits`() = runTest {
        txns.save(draft(TransactionType.EXPENSE, "12.50"))
        val change = ChangeBaseCurrency(db.settingsDao(), db.accountDao(), db.txnDao(), tx, clock)
        val preview = change.preview(CurrencyUnit.of("JPY"))
        assertTrue(preview.roundsAmounts)
        change(CurrencyUnit.of("JPY"))
        assertEquals("JPY", settings.current().baseCurrency.code.value)
        val item = txns.recent(1).first().single()
        assertEquals(Money(12, CurrencyUnit.of("JPY")), item.transaction.amount) // ₹12.50 → ¥12 (half-even)
        assertEquals(Money(9988, CurrencyUnit.of("JPY")), balances()[hdfc])       // 10000 − 12.50 → 9987.50 → ¥9,988
    }

    @Test
    fun `money formatting`() {
        val f = MoneyFormatter()
        assertEquals("₹1,24,000", f.format(Money.of("124000", inr)))
        assertEquals("₹38,420.50", f.format(Money.of("38420.5", inr)))
        assertEquals("₹3,840.00", f.format(Money.of("3840", inr), MoneyStyle.Full))
        assertEquals("−₹3,840", f.format(Money.of("-3840", inr)))
        assertEquals("+₹2,400", f.format(Money.of("2400", inr), sign = SignStyle.Always))
        assertEquals("1,24,000", f.formatNumber(Money.of("124000", inr)))
    }

    private fun cats() = com.notjedi.tally.core.data.repository.DefaultCategoryRepository(db.categoryDao(), clock, tx)

    @Test
    fun `default sub-categories are seeded under their main category`() = runTest {
        val delivery = db.categoryDao().byId("cat_food_delivery")!!
        assertEquals("Delivery", delivery.name)
        assertEquals("cat_food", delivery.parentId)
        assertEquals("cat_investments", db.categoryDao().byId("cat_investments_stocks")!!.parentId)
        assertEquals("INCOME", db.categoryDao().byId("cat_cashback")!!.kind)
    }

    @Test
    fun `merge moves transactions, merchant defaults and sub-categories, then removes it`() = runTest {
        val repo = cats()
        val shop = people.create("Corner cafe", com.notjedi.tally.core.model.counterparty.CounterpartyKind.MERCHANT, CategoryId("cat_food"))
        txns.save(draft(TransactionType.EXPENSE, "120", cat = "cat_food"))
        txns.save(draft(TransactionType.EXPENSE, "80", cat = "cat_food_coffee_and_snacks"))
        repo.merge(CategoryId("cat_food"), CategoryId("cat_groceries"))
        assertNull(db.categoryDao().byId("cat_food"))
        assertEquals(1, db.categoryDao().txnCount("cat_groceries"))
        assertEquals("cat_groceries", db.categoryDao().byId("cat_food_coffee_and_snacks")!!.parentId)
        assertEquals(CategoryId("cat_groceries"), people.get(shop)!!.defaultCategoryId)
        // Into a sub-category: subs move under its main category, still one level deep.
        repo.merge(CategoryId("cat_transport"), CategoryId("cat_groceries_supermarket"))
        assertEquals("cat_groceries", db.categoryDao().byId("cat_transport_fuel")!!.parentId)
    }

    @Test
    fun `delete only removes unused categories and never transactions`() = runTest {
        val repo = cats()
        txns.save(draft(TransactionType.EXPENSE, "50", cat = "cat_food_delivery"))
        assertEquals(false, repo.delete(CategoryId("cat_food_delivery")))
        assertEquals(false, repo.delete(CategoryId("cat_food"))) // has sub-categories
        assertEquals(true, repo.delete(CategoryId("cat_food_restaurants")))
        assertNull(db.categoryDao().byId("cat_food_restaurants"))
        assertEquals(1, db.categoryDao().txnCount("cat_food_delivery"))
    }

    @Test
    fun `one level only - a category with subs can't become a sub`() = runTest {
        val repo = cats()
        val food = repo.get(CategoryId("cat_food"))!!
        val ex = runCatching { repo.save(food.copy(parentId = CategoryId("cat_groceries"))) }.exceptionOrNull()
        assertTrue(ex is com.notjedi.tally.core.data.repository.CategoryRuleException)
        val coffee = repo.get(CategoryId("cat_food_coffee_and_snacks"))!!
        repo.save(coffee.copy(parentId = null)) // make it a main category
        assertNull(db.categoryDao().byId("cat_food_coffee_and_snacks")!!.parentId)
    }

    @Test
    fun `reorder sets the order you see`() = runTest {
        val repo = cats()
        repo.reorder(listOf(CategoryId("cat_travel"), CategoryId("cat_food")))
        assertEquals(0, db.categoryDao().byId("cat_travel")!!.sortOrder)
        assertEquals(1, db.categoryDao().byId("cat_food")!!.sortOrder)
    }
}
