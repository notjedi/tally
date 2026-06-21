package com.notjedi.tally.core.domain

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.TallyDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CategorySeederTest {
    private lateinit var db: TallyDatabase
    private lateinit var seeder: CategorySeeder

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TallyDatabase::class.java,
        ).allowMainThreadQueries().build()
        seeder = CategorySeeder(db.categoryDao())
    }

    @After fun tearDown() = db.close()

    @Test fun seedIfEmptyInsertsDefaultTaxonomy() = runTest {
        seeder.seedIfEmpty()
        val count = db.categoryDao().count()
        assertThat(count).isGreaterThan(0)
    }

    @Test fun seedIfEmptyCreatesTopLevelCategories() = runTest {
        seeder.seedIfEmpty()
        db.categoryDao().observeTopLevel().test {
            val topLevel = awaitItem()
            assertThat(topLevel.size).isGreaterThan(0)
            val names = topLevel.map { it.name }
            // Full Cashiro taxonomy: Food & Drinks and Groceries are distinct top-level categories.
            assertThat(names).containsAtLeast("Food & Drinks", "Groceries", "Subscription")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun topLevelCategoriesCarryEmojiIcon() = runTest {
        seeder.seedIfEmpty()
        db.categoryDao().observeTopLevel().test {
            val food = awaitItem().first { it.name == "Food & Drinks" }
            assertThat(food.icon).isNotEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun foodCategoryHasChildren() = runTest {
        seeder.seedIfEmpty()
        db.categoryDao().observeTopLevel().test {
            val topLevel = awaitItem()
            val food = topLevel.first { it.name == "Food & Drinks" }
            cancelAndIgnoreRemainingEvents()
            db.categoryDao().observeChildren(food.id).test {
                val children = awaitItem()
                assertThat(children.size).isGreaterThan(0)
                val childNames = children.map { it.name }
                assertThat(childNames).containsAtLeast("Eating out", "Fast Food")
                // Children inherit the parent color so picker tiles render a solid tint (not transparent).
                assertThat(children.all { it.color != 0 }).isTrue()
                assertThat(children.all { it.icon?.isNotEmpty() == true }).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }
    }

    @Test fun transferCategoryIsHiddenFromTopLevel() = runTest {
        seeder.seedIfEmpty()
        db.categoryDao().observeTopLevel().test {
            // Reserved transfer category is archived → must not surface in pickers.
            assertThat(awaitItem().map { it.name }).doesNotContain("Transfer")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun seedIfEmptyIsIdempotent() = runTest {
        seeder.seedIfEmpty()
        val countAfterFirst = db.categoryDao().count()
        seeder.seedIfEmpty()
        val countAfterSecond = db.categoryDao().count()
        assertThat(countAfterSecond).isEqualTo(countAfterFirst)
    }

    @Test fun reseedReplacesWithoutDuplicating() = runTest {
        seeder.seedIfEmpty()
        val countAfterSeed = db.categoryDao().count()
        seeder.reseed()
        // reseed clears then re-inserts → same taxonomy, no duplicates
        assertThat(db.categoryDao().count()).isEqualTo(countAfterSeed)
    }
}
