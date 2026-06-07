package com.notjedi.tally.core.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.TallyDatabase
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.db.entity.TagEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.CategoryKind
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BudgetTagRepositoryTest {
    private lateinit var db: TallyDatabase
    private lateinit var budgetRepo: BudgetRepository
    private lateinit var tagRepo: TagRepository

    private var budgetId = 0L
    private var txnId = 0L
    private var catId1 = 0L
    private var catId2 = 0L

    @Before fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TallyDatabase::class.java,
        ).allowMainThreadQueries().build()
        budgetRepo = BudgetRepositoryImpl(db.budgetDao(), db.budgetCategoryDao(), db.transactionBudgetTagDao())
        tagRepo = TagRepositoryImpl(db.tagDao(), db.transactionTagDao())

        // Seed prerequisite data
        val accId = db.accountDao().insert(AccountEntity(name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
        txnId = db.transactionDao().insert(TransactionEntity(type = TxnType.EXPENSE, amountMinor = Money(100), accountId = accId, timestamp = 1000L, createdAt = 0L, updatedAt = 0L))
        catId1 = db.categoryDao().insert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        catId2 = db.categoryDao().insert(CategoryEntity(name = "Transport", kind = CategoryKind.EXPENSE))
        val budget = BudgetEntity(name = "Monthly", kind = BudgetKind.SPENDING, scope = BudgetScope.CATEGORIES, amountMinor = Money(50000), period = BudgetPeriod.MONTHLY)
        budgetId = budgetRepo.upsert(budget)
    }

    @After fun tearDown() = db.close()

    @Test fun setCategoriesStoresCategoryLinks() = runTest {
        budgetRepo.setCategories(budgetId, listOf(catId1, catId2))
        db.budgetCategoryDao().observeByBudget(budgetId).test {
            val links = awaitItem()
            assertThat(links.map { it.categoryId }).containsExactly(catId1, catId2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setCategoriesReplacesExistingLinks() = runTest {
        budgetRepo.setCategories(budgetId, listOf(catId1, catId2))
        budgetRepo.setCategories(budgetId, listOf(catId1)) // replace with only catId1
        db.budgetCategoryDao().observeByBudget(budgetId).test {
            val links = awaitItem()
            assertThat(links).hasSize(1)
            assertThat(links[0].categoryId).isEqualTo(catId1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun tagTransactionUpsertsJoinRow() = runTest {
        budgetRepo.tagTransaction(txnId, budgetId, included = false)
        db.transactionBudgetTagDao().observeByTransaction(txnId).test {
            val tags = awaitItem()
            assertThat(tags).hasSize(1)
            assertThat(tags[0].budgetId).isEqualTo(budgetId)
            assertThat(tags[0].included).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun tagTransactionUpdatesExistingRow() = runTest {
        budgetRepo.tagTransaction(txnId, budgetId, included = false)
        budgetRepo.tagTransaction(txnId, budgetId, included = true)
        db.transactionBudgetTagDao().observeByTransaction(txnId).test {
            val tags = awaitItem()
            assertThat(tags).hasSize(1)
            assertThat(tags[0].included).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setTransactionTagsStoresTags() = runTest {
        val tagId1 = tagRepo.upsert(TagEntity(name = "urgent", color = 0xFF0000))
        val tagId2 = tagRepo.upsert(TagEntity(name = "recurring", color = 0x00FF00))
        tagRepo.setTransactionTags(txnId, listOf(tagId1, tagId2))
        db.transactionTagDao().observeByTransaction(txnId).test {
            val tags = awaitItem()
            assertThat(tags.map { it.tagId }).containsExactly(tagId1, tagId2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setTransactionTagsReplacesExistingTags() = runTest {
        val tagId1 = tagRepo.upsert(TagEntity(name = "urgent", color = 0xFF0000))
        val tagId2 = tagRepo.upsert(TagEntity(name = "recurring", color = 0x00FF00))
        tagRepo.setTransactionTags(txnId, listOf(tagId1, tagId2))
        tagRepo.setTransactionTags(txnId, listOf(tagId2)) // replace with only tagId2
        db.transactionTagDao().observeByTransaction(txnId).test {
            val tags = awaitItem()
            assertThat(tags).hasSize(1)
            assertThat(tags[0].tagId).isEqualTo(tagId2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun observeAllBudgetsWorks() = runTest {
        budgetRepo.observeAll().test {
            val list = awaitItem()
            assertThat(list).hasSize(1)
            assertThat(list[0].name).isEqualTo("Monthly")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun observeAllTagsWorks() = runTest {
        tagRepo.upsert(TagEntity(name = "food", color = 0))
        tagRepo.observeAll().test {
            val list = awaitItem()
            assertThat(list).hasSize(1)
            assertThat(list[0].name).isEqualTo("food")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
