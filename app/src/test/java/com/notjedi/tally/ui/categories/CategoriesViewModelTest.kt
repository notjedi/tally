package com.notjedi.tally.ui.categories

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.CategoryKind
import com.notjedi.tally.core.repository.CategoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoriesViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    // In-memory fake: stores all categories, observeTopLevel/observeChildren filter live
    private val allCategories = MutableStateFlow<List<CategoryEntity>>(emptyList())
    private var nextId = 1L

    private val fakeCategoryRepo = object : CategoryRepository {
        override fun observeTopLevel(): Flow<List<CategoryEntity>> =
            allCategories.map { cats -> cats.filter { it.parentId == null && !it.archived } }

        override fun observeChildren(parentId: Long): Flow<List<CategoryEntity>> =
            allCategories.map { cats -> cats.filter { it.parentId == parentId && !it.archived } }

        override suspend fun upsert(category: CategoryEntity): SaveResult {
            // enforce 2-level: if parentId's parent is not null → too deep
            if (category.parentId != null) {
                val parent = allCategories.value.find { it.id == category.parentId }
                if (parent?.parentId != null) {
                    return SaveResult.Invalid(listOf(ValidationError.CategoryTooDeep))
                }
            }
            return if (category.id == 0L) {
                val id = nextId++
                allCategories.value = allCategories.value + category.copy(id = id)
                SaveResult.Ok(id)
            } else {
                allCategories.value = allCategories.value.map {
                    if (it.id == category.id) category else it
                }
                SaveResult.Ok(category.id)
            }
        }

        override suspend fun setArchived(id: Long, archived: Boolean) {
            allCategories.value = allCategories.value.map {
                if (it.id == id) it.copy(archived = archived) else it
            }
        }

        override suspend fun count(): Int = allCategories.value.size
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    private fun makeVm() = CategoriesViewModel(categoryRepo = fakeCategoryRepo)

    @Test
    fun `empty state has no nodes`() = runTest {
        val vm = makeVm()
        vm.state.test {
            val s = awaitItem()
            assertThat(s.nodes).isEmpty()
            assertThat(s.error).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `top-level categories appear as nodes`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial empty

            allCategories.value = listOf(
                CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE),
                CategoryEntity(id = 2L, name = "Salary", kind = CategoryKind.INCOME),
            )
            val s = awaitItem()
            assertThat(s.nodes).hasSize(2)
            assertThat(s.nodes.map { it.category.name }).containsExactly("Food", "Salary")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `children appear under parent node`() = runTest {
        val vm = makeVm()
        allCategories.value = listOf(
            CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE),
            CategoryEntity(id = 2L, name = "Restaurants", kind = CategoryKind.EXPENSE, parentId = 1L),
            CategoryEntity(id = 3L, name = "Groceries", kind = CategoryKind.EXPENSE, parentId = 1L),
        )
        vm.state.test {
            val s = awaitItem()
            assertThat(s.nodes).hasSize(1)
            assertThat(s.nodes[0].category.name).isEqualTo("Food")
            assertThat(s.nodes[0].children).hasSize(2)
            assertThat(s.nodes[0].children.map { it.name }).containsExactly("Restaurants", "Groceries")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `addCategory inserts a top-level category`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // empty

            vm.onEvent(CategoriesEvent.Add(name = "Food", kind = CategoryKind.EXPENSE, parentId = null, color = 0xFF0000))
            val s = awaitItem()
            assertThat(s.nodes).hasSize(1)
            assertThat(s.nodes[0].category.name).isEqualTo("Food")
            assertThat(s.error).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `addCategory with grandparent sets error and does not insert`() = runTest {
        // Set up: parent (id=1) is itself a child (parentId=0 imaginary root won't work,
        // but we need parent.parentId != null to trigger the too-deep logic)
        // Create root (id=1), child (id=2, parentId=1), then try to add grandchild with parentId=2
        allCategories.value = listOf(
            CategoryEntity(id = 1L, name = "Root", kind = CategoryKind.EXPENSE),
            CategoryEntity(id = 2L, name = "Child", kind = CategoryKind.EXPENSE, parentId = 1L),
        )
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial nodes

            vm.onEvent(
                CategoriesEvent.Add(
                    name = "Grandchild",
                    kind = CategoryKind.EXPENSE,
                    parentId = 2L,  // 2 already has a parent → too deep
                    color = 0,
                )
            )
            val s = awaitItem()
            assertThat(s.error).isNotNull()
            assertThat(s.error).contains("2 levels")
            // node count unchanged (1 top-level, "Root")
            assertThat(s.nodes).hasSize(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `archive removes category from nodes`() = runTest {
        allCategories.value = listOf(
            CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE),
            CategoryEntity(id = 2L, name = "Salary", kind = CategoryKind.INCOME),
        )
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.nodes.size < 2) s = awaitItem()

            vm.onEvent(CategoriesEvent.Archive(id = 1L))
            s = awaitItem()
            assertThat(s.nodes).hasSize(1)
            assertThat(s.nodes[0].category.name).isEqualTo("Salary")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `edit updates a category`() = runTest {
        allCategories.value = listOf(
            CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE),
        )
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.nodes.isEmpty()) s = awaitItem()

            val updated = s.nodes[0].category.copy(name = "Dining")
            vm.onEvent(CategoriesEvent.Edit(updated))
            s = awaitItem()
            assertThat(s.nodes[0].category.name).isEqualTo("Dining")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `dismissError clears error`() = runTest {
        allCategories.value = listOf(
            CategoryEntity(id = 1L, name = "Root", kind = CategoryKind.EXPENSE),
            CategoryEntity(id = 2L, name = "Child", kind = CategoryKind.EXPENSE, parentId = 1L),
        )
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(
                CategoriesEvent.Add("Grandchild", CategoryKind.EXPENSE, parentId = 2L, color = 0)
            )
            var s = awaitItem()
            assertThat(s.error).isNotNull()

            vm.onEvent(CategoriesEvent.DismissError)
            s = awaitItem()
            assertThat(s.error).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
