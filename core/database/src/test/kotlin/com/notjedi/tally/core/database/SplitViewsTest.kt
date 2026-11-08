package com.notjedi.tally.core.database

import androidx.test.core.app.ApplicationProvider
import com.notjedi.tally.core.database.dao.TxnQueryFilter
import com.notjedi.tally.core.database.dao.TxnSql
import com.notjedi.tally.core.database.entity.AccountEntity
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.CategoryEntity
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.database.entity.SettingsEntity
import com.notjedi.tally.core.database.entity.SplitEntity
import com.notjedi.tally.core.database.entity.SplitShareEntity
import com.notjedi.tally.core.database.entity.TxnEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SplitViewsTest {
    private lateinit var db: TallyDatabase

    @Before
    fun setUp() = runTest {
        db = TallyDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        listOf("me", "arjun", "meera").forEach {
            db.counterpartyDao().insert(CounterpartyEntity(it, "PERSON", it, "USER", "Sky", null, null, null, null, null, false, it == "me", null, null, false, null, 0, 0))
        }
        db.accountDao().upsert(AccountEntity("hdfc", "HDFC", "BANK", "INR", 100_000, null, null, "Sky", 0, true, null, 0, 0))
        db.categoryDao().insertAll(listOf(CategoryEntity("food", "Food", "EXPENSE", "food", "Sun", null, true, 0, null, 0, 0)))
        db.settingsDao().upsert(SettingsEntity(1, "INR", 1, "MONDAY", "hdfc", "me", null, 0, 0))

        // Dinner ₹300 you paid, split 3 ways. Movie ₹600 Arjun paid, you + Arjun.
        db.txnDao().insert(
            listOf(
                txn("dinner", "hdfc", 30_000, "2026-11-20"),
                txn("movie", null, 60_000, "2026-11-21"),
                txn("solo", "hdfc", 5_000, "2026-11-21"),
            ),
        )
        val split = db.splitDao()
        split.insert(SplitEntity("s1", "dinner", "EQUAL", "me", null, 0, 0))
        split.insertShares(listOf(share("s1", "me", 10_000), share("s1", "arjun", 10_000), share("s1", "meera", 10_000)))
        split.insert(SplitEntity("s2", "movie", "EQUAL", "arjun", null, 0, 0))
        split.insertShares(listOf(share("s2", "me", 30_000), share("s2", "arjun", 30_000)))
    }

    @After
    fun tearDown() = db.close()

    private fun txn(id: String, account: String?, amount: Long, date: String) =
        TxnEntity(id, "EXPENSE", null, account, amount, null, "food", null, null, java.time.LocalDate.parse(date).toEpochDay() * 86_400_000, date, "MANUAL", null, false, 0, 0)

    private fun share(split: String, who: String, amount: Long) = SplitShareEntity("$split-$who", split, who, amount, null)

    @Test
    fun `spend counts only your share, fronted is what you paid for others`() = runTest {
        val days = db.txnDao().observeDayTotals("2026-11-01", "2026-11-30").first().associateBy { it.localDate }
        assertEquals(10_000L, days["2026-11-20"]!!.spent)
        assertEquals(20_000L, days["2026-11-20"]!!.fronted)
        // Movie: Arjun paid, your share ₹300 is your spend; nothing fronted. Plus solo ₹50.
        assertEquals(30_000L + 5_000L, days["2026-11-21"]!!.spent)
        assertEquals(0L, days["2026-11-21"]!!.fronted)
    }

    @Test
    fun `balances only track debts involving you`() = runTest {
        val b = db.splitDao().observeBalances().first().associate { it.personId to it.balanceMinor }
        // Arjun owes you ₹100 (dinner) and you owe him ₹300 (movie) → net −₹200.
        assertEquals(10_000L - 30_000L, b["arjun"])
        assertEquals(10_000L, b["meera"])
        assertNull(b["me"])
    }

    @Test
    fun `allocations reduce what's open, oldest first`() = runTest {
        db.splitDao().insertAllocations(listOf(AllocationEntity("a1", "s1-meera", null, 10_000, "PAYMENT", 0)))
        val b = db.splitDao().observeBalances().first().associate { it.personId to (it.balanceMinor to it.openCount) }
        assertEquals(0L to 0, b["meera"])
        assertEquals(listOf("s2-me"), db.splitDao().openShares("arjun", theyOwe = false).map { it.shareId })
        assertEquals(listOf("s1-arjun"), db.splitDao().openShares("arjun", theyOwe = true).map { it.shareId })
    }

    @Test
    fun `rows carry split info and the splits filter works`() = runTest {
        val rows = db.txnDao().rows(TxnSql.activity(TxnQueryFilter(onlySplits = true))).associateBy { it.txn.id }
        assertEquals(setOf("dinner", "movie"), rows.keys)
        assertEquals(3, rows["dinner"]!!.splitCount)
        assertEquals(10_000L, rows["dinner"]!!.myShareMinor)
        assertEquals(20_000L, rows["dinner"]!!.splitOpenMinor)
        assertEquals(-30_000L, rows["movie"]!!.splitOpenMinor)
    }

    @Test
    fun `deleting a split transaction cascades split, shares and allocations`() = runTest {
        db.splitDao().insertAllocations(listOf(AllocationEntity("a1", "s1-meera", null, 10_000, "PAYMENT", 0)))
        db.txnDao().delete(listOf(db.txnDao().byId("dinner")!!))
        assertNull(db.splitDao().byTxn("dinner"))
        assertEquals(1, db.splitDao().count())
    }
}
