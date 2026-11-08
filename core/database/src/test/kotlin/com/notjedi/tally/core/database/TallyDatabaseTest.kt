package com.notjedi.tally.core.database

import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import com.notjedi.tally.core.database.dao.TxnQueryFilter
import com.notjedi.tally.core.database.dao.TxnSql
import com.notjedi.tally.core.database.entity.AccountEntity
import com.notjedi.tally.core.database.entity.CategoryEntity
import com.notjedi.tally.core.database.entity.CounterpartyAliasEntity
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.database.entity.TxnEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TallyDatabaseTest {
    private lateinit var db: TallyDatabase
    private val txn get() = db.txnDao()

    @Before
    fun setUp() = runTest {
        db = TallyDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        db.accountDao().upsert(account("hdfc", "HDFC", opening = 100_000))
        db.accountDao().upsert(account("cash", "Cash"))
        db.categoryDao().insertAll(
            listOf(category("food", "Food & drink", "EXPENSE"), category("salary", "Salary", "INCOME")),
        )
        db.counterpartyDao().insert(counterparty("toit", "Toit Brewpub", "MERCHANT"))
        db.counterpartyDao().insert(counterparty("arjun", "Arjun K", "PERSON"))
        db.counterpartyDao().insertAlias(alias("arjun", "UPI", "arjun.k@okhdfc"))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seedLedger() {
        txn.insert(
            listOf(
                row("e1", "EXPENSE", "hdfc", 30_000, date = "2026-11-24", at = 2, category = "food", cp = "toit", note = "Friday night"),
                row("i1", "INCOME", "hdfc", 50_000, date = "2026-11-01", category = "salary"),
                row("x1", "EXPENSE", "hdfc", 9_999, date = "2026-11-24", at = 1, category = "food", exclude = true),
                row("p1", "EXPENSE", "cash", 12_000, date = "2026-11-23", category = "food", cp = "arjun"),
                row("t-out", "TRANSFER", "hdfc", 20_000, date = "2026-11-20", direction = "OUT", transfer = "t1"),
                row("t-in", "TRANSFER", "cash", 20_000, date = "2026-11-20", direction = "IN", transfer = "t1"),
                // Phase 2 shape: someone else paid, no account. Must not touch balances.
                row("o1", "EXPENSE", null, 5_000, date = "2026-11-22", category = "food"),
            ),
        )
    }

    @Test
    fun `balances include both transfer legs and ignore account-less rows`() = runTest {
        seedLedger()
        val balances = db.accountDao().observeWithBalances(false).first().associate { it.account.id to it.balanceMinor }
        // HDFC: 1000 − 300 + 500 − 99.99 − 200
        assertEquals(100_000L - 30_000 + 50_000 - 9_999 - 20_000, balances["hdfc"])
        // Cash: −120 + 200
        assertEquals(-12_000L + 20_000, balances["cash"])
    }

    @Test
    fun `day totals skip transfers and excluded rows`() = runTest {
        seedLedger()
        val totals = txn.observeDayTotals("2026-11-01", "2026-11-30").first().associateBy { it.localDate }
        assertEquals(30_000L, totals["2026-11-24"]!!.spent)
        assertEquals(50_000L, totals["2026-11-01"]!!.income)
        assertNull(totals["2026-11-20"])
        assertEquals(5_000L, totals["2026-11-22"]!!.spent)
    }

    @Test
    fun `all-accounts view merges a transfer pair into its OUT leg`() = runTest {
        seedLedger()
        val rows = txn.rows(TxnSql.activity(TxnQueryFilter()))
        val transfers = rows.filter { it.txn.type == "TRANSFER" }
        assertEquals(listOf("t-out"), transfers.map { it.txn.id })
        assertEquals("HDFC", transfers.single().accountName)
        assertEquals("Cash", transfers.single().otherAccountName)
        assertEquals(listOf("e1", "x1", "p1", "o1", "t-out", "i1"), rows.map { it.txn.id })
    }

    @Test
    fun `account filter shows that account's own leg`() = runTest {
        seedLedger()
        val rows = txn.rows(TxnSql.activity(TxnQueryFilter(accountId = "cash")))
        assertEquals(listOf("p1", "t-in"), rows.map { it.txn.id })
    }

    @Test
    fun `search matches note, counterparty name, alias and amount`() = runTest {
        seedLedger()
        assertEquals(listOf("e1"), txn.rows(TxnSql.activity(TxnQueryFilter(search = "frid"))).map { it.txn.id })
        assertEquals(listOf("e1"), txn.rows(TxnSql.activity(TxnQueryFilter(search = "toi"))).map { it.txn.id })
        assertEquals(listOf("p1"), txn.rows(TxnSql.activity(TxnQueryFilter(search = "okhdfc"))).map { it.txn.id })
        assertEquals(
            listOf("p1"),
            txn.rows(TxnSql.activity(TxnQueryFilter(search = "120", searchAmountMinor = 11_900L..12_100L))).map { it.txn.id },
        )
        assertEquals(
            listOf("e1", "x1", "p1", "o1"),
            txn.rows(TxnSql.activity(TxnQueryFilter(search = "food"))).map { it.txn.id },
        )
    }

    @Test
    fun `type and date filters`() = runTest {
        seedLedger()
        val rows = txn.rows(TxnSql.activity(TxnQueryFilter(types = setOf("INCOME"), fromDate = "2026-11-01", toDate = "2026-11-30")))
        assertEquals(listOf("i1"), rows.map { it.txn.id })
    }

    @Test
    fun `an alias can belong to only one counterparty`() = runTest {
        assertThrows(SQLiteConstraintException::class.java) {
            kotlinx.coroutines.runBlocking { db.counterpartyDao().insertAlias(alias("toit", "UPI", "arjun.k@okhdfc", id = "dup")) }
        }
    }

    @Test
    fun `aliases cascade when a counterparty is deleted`() = runTest {
        db.counterpartyDao().delete("arjun")
        assertNull(db.counterpartyDao().aliasByValue("UPI", "arjun.k@okhdfc"))
    }

    @Test
    fun `an account with transactions cannot be deleted`() = runTest {
        seedLedger()
        assertThrows(SQLiteConstraintException::class.java) {
            db.openHelper.writableDatabase.execSQL("DELETE FROM account WHERE id = 'cash'")
        }
    }

    @Test
    fun `counterparty search by name prefix and alias`() = runTest {
        val cp = db.counterpartyDao()
        assertEquals(listOf("toit"), cp.observeSearch(TxnSql.ftsMatch("to")!!, "%to%", null, 10).first().map { it.id })
        assertEquals(listOf("arjun"), cp.observeSearch(TxnSql.ftsMatch("okhdfc")!!, "%okhdfc%", null, 10).first().map { it.id })
        assertEquals(listOf("arjun"), cp.observeSearch(TxnSql.ftsMatch("ar")!!, "%ar%", "PERSON", 10).first().map { it.id })
    }

    // ---- builders ----

    private fun account(id: String, name: String, opening: Long = 0) =
        AccountEntity(id, name, "BANK", "INR", opening, null, null, "Sky", 0, true, null, 0, 0)

    private fun category(id: String, name: String, kind: String) =
        CategoryEntity(id, name, kind, "food", "Sun", null, true, 0, null, 0, 0)

    private fun counterparty(id: String, name: String, kind: String) =
        CounterpartyEntity(id, kind, name, "USER", "Sky", null, null, null, null, null, false, false, null, null, false, null, 0, 0)

    private fun alias(cp: String, kind: String, value: String, id: String = "$cp-$kind") =
        CounterpartyAliasEntity(id, cp, kind, value, value, "USER", 0)

    private fun row(
        id: String,
        type: String,
        account: String?,
        amount: Long,
        date: String,
        at: Int = 0,
        category: String? = null,
        cp: String? = null,
        note: String? = null,
        direction: String? = null,
        transfer: String? = null,
        exclude: Boolean = false,
    ) = TxnEntity(
        id, type, direction, account, amount, transfer, category, cp, note,
        occurredAt = java.time.LocalDate.parse(date).toEpochDay() * 86_400_000 + at,
        localDate = date, source = "MANUAL", sourceRef = null, excludeFromReports = exclude, createdAt = 0, updatedAt = 0,
    )
}
