package com.notjedi.tally.core.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.TallyDatabase
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.CategoryKind
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CategoryRepositoryTest {
    private lateinit var db: TallyDatabase
    private lateinit var repo: CategoryRepository

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TallyDatabase::class.java,
        ).allowMainThreadQueries().build()
        repo = CategoryRepositoryImpl(db.categoryDao())
    }

    @After fun tearDown() = db.close()

    @Test fun upsertTopLevelSucceeds() = runTest {
        val result = repo.upsert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        assertThat(result).isInstanceOf(SaveResult.Ok::class.java)
        assertThat((result as SaveResult.Ok).id).isGreaterThan(0L)
    }

    @Test fun upsertOneLevelChildSucceeds() = runTest {
        val parentResult = repo.upsert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        val parentId = (parentResult as SaveResult.Ok).id
        val childResult = repo.upsert(CategoryEntity(name = "Groceries", kind = CategoryKind.EXPENSE, parentId = parentId))
        assertThat(childResult).isInstanceOf(SaveResult.Ok::class.java)
    }

    @Test fun upsertTwoLevelChildReturnsCategoryTooDeep() = runTest {
        val parentResult = repo.upsert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        val parentId = (parentResult as SaveResult.Ok).id
        val childResult = repo.upsert(CategoryEntity(name = "Groceries", kind = CategoryKind.EXPENSE, parentId = parentId))
        val childId = (childResult as SaveResult.Ok).id
        // Try to add a grandchild — should fail
        val grandChildResult = repo.upsert(CategoryEntity(name = "Organic", kind = CategoryKind.EXPENSE, parentId = childId))
        assertThat(grandChildResult).isInstanceOf(SaveResult.Invalid::class.java)
        assertThat((grandChildResult as SaveResult.Invalid).errors).contains(ValidationError.CategoryTooDeep)
    }

    @Test fun observeTopLevelOnlyReturnsRoots() = runTest {
        val parentResult = repo.upsert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        val parentId = (parentResult as SaveResult.Ok).id
        repo.upsert(CategoryEntity(name = "Groceries", kind = CategoryKind.EXPENSE, parentId = parentId))
        repo.observeTopLevel().test {
            val list = awaitItem()
            assertThat(list).hasSize(1)
            assertThat(list[0].name).isEqualTo("Food")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun observeChildrenReturnsOnlyChildrenOfParent() = runTest {
        val parentResult = repo.upsert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        val parentId = (parentResult as SaveResult.Ok).id
        repo.upsert(CategoryEntity(name = "Groceries", kind = CategoryKind.EXPENSE, parentId = parentId))
        repo.upsert(CategoryEntity(name = "Dining", kind = CategoryKind.EXPENSE, parentId = parentId))
        repo.observeChildren(parentId).test {
            val list = awaitItem()
            assertThat(list).hasSize(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun countReturnsAllCategories() = runTest {
        repo.upsert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        repo.upsert(CategoryEntity(name = "Transport", kind = CategoryKind.EXPENSE))
        assertThat(repo.count()).isEqualTo(2)
    }

    @Test fun setArchivedHidesFromObserveTopLevel() = runTest {
        val result = repo.upsert(CategoryEntity(name = "Food", kind = CategoryKind.EXPENSE))
        val id = (result as SaveResult.Ok).id
        repo.setArchived(id, true)
        repo.observeTopLevel().test {
            val list = awaitItem()
            assertThat(list).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
