package com.notjedi.tally.ui.budgets

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.core.model.CategoryKind
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.repository.BudgetRepository
import com.notjedi.tally.core.repository.CategoryRepository
import com.notjedi.tally.core.settings.Settings
import com.notjedi.tally.core.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class BudgetFormViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val savedBudgets = mutableListOf<BudgetEntity>()
    private val budgetsFlow = MutableStateFlow<List<BudgetEntity>>(emptyList())
    private val setCategoriCalls = mutableListOf<Pair<Long, List<Long>>>()

    private val fakeBudgetRepo = object : BudgetRepository {
        override fun observeAll(): Flow<List<BudgetEntity>> = budgetsFlow

        override suspend fun upsert(budget: BudgetEntity): Long {
            val id = if (budget.id == 0L) (savedBudgets.size + 1).toLong() else budget.id
            val saved = budget.copy(id = id)
            savedBudgets.removeIf { it.id == id }
            savedBudgets.add(saved)
            budgetsFlow.value = savedBudgets.toList()
            return id
        }

        override suspend fun setCategories(budgetId: Long, categoryIds: List<Long>) {
            setCategoriCalls.add(budgetId to categoryIds)
        }

        override suspend fun categoryIdsFor(budgetId: Long): List<Long> =
            setCategoriCalls.lastOrNull { it.first == budgetId }?.second ?: emptyList()

        override suspend fun tagTransaction(transactionId: Long, budgetId: Long, included: Boolean) = Unit
    }

    private val allCategoriesFlow = MutableStateFlow<List<CategoryEntity>>(emptyList())

    private val fakeCategoryRepo = object : CategoryRepository {
        override fun observeTopLevel(): Flow<List<CategoryEntity>> = allCategoriesFlow
        override fun observeChildren(parentId: Long): Flow<List<CategoryEntity>> =
            MutableStateFlow(emptyList())
        override suspend fun upsert(category: CategoryEntity) =
            com.notjedi.tally.core.domain.SaveResult.Ok(0L)
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
        override suspend fun count(): Int = 0
    }

    private val fakeSettingsRepo = object : SettingsRepository {
        override val settings: Flow<Settings> = MutableStateFlow(Settings())
        override suspend fun setCurrency(code: String) = Unit
        override suspend fun setLocale(tag: String) = Unit
        override suspend fun setThemeMode(mode: String) = Unit
        override suspend fun setUseDynamic(value: Boolean) = Unit
        override suspend fun setPreset(id: String) = Unit
        override suspend fun setCustomSeed(argb: Int?) = Unit
        override suspend fun setAmoled(value: Boolean) = Unit
        override suspend fun setContrast(value: String) = Unit
        override suspend fun setPaletteStyle(value: String) = Unit
        override suspend fun setAnimations(value: Boolean) = Unit
        override suspend fun setUseGroupingSeparator(value: Boolean) = Unit
        override suspend fun setCategorySeedVersion(value: Int) = Unit
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        savedBudgets.clear()
        setCategoriCalls.clear()
    }

    private fun makeVm(id: Long = 0L) = BudgetFormViewModel(
        budgetRepo = fakeBudgetRepo,
        categoryRepo = fakeCategoryRepo,
        settingsRepo = fakeSettingsRepo,
        savedStateHandle = SavedStateHandle(mapOf("id" to id)),
    )

    @Test
    fun `initial state has SPENDING MONTHLY ALL defaults`() = runTest {
        val vm = makeVm()
        val s = vm.state.value
        assertThat(s.kind).isEqualTo(BudgetKind.SPENDING)
        assertThat(s.period).isEqualTo(BudgetPeriod.MONTHLY)
        assertThat(s.scope).isEqualTo(BudgetScope.ALL)
        assertThat(s.side).isEqualTo(BudgetSide.EXPENSE)
        assertThat(s.saved).isFalse()
    }

    @Test
    fun `save SPENDING MONTHLY ALL with amount stores correct minor units`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial

            vm.onEvent(BudgetFormEvent.SetName("Groceries"))
            // Minor-unit keypad: type 500000 → ₹5000.00 → 500000 minor
            "500000".forEach { vm.onEvent(BudgetFormEvent.Digit(it)) }
            vm.onEvent(BudgetFormEvent.Save)

            // Drain until saved
            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            assertThat(s.saved).isTrue()
            assertThat(savedBudgets).hasSize(1)
            val budget = savedBudgets[0]
            assertThat(budget.name).isEqualTo("Groceries")
            // INR, fractionDigits=2: 5000 * 100 = 500000
            assertThat(budget.amountMinor.minor).isEqualTo(500_000L)
            assertThat(budget.kind).isEqualTo(BudgetKind.SPENDING)
            assertThat(budget.scope).isEqualTo(BudgetScope.ALL)
            assertThat(budget.side).isEqualTo(BudgetSide.EXPENSE)
            assertThat(budget.period).isEqualTo(BudgetPeriod.MONTHLY)
            assertThat(budget.rollingMonths).isNull()
            assertThat(budget.startDate).isNull()
            assertThat(budget.endDate).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `save CATEGORIES scope calls setCategories with selected ids`() = runTest {
        val categories = listOf(
            CategoryEntity(id = 10L, name = "Food", kind = CategoryKind.EXPENSE),
            CategoryEntity(id = 20L, name = "Transport", kind = CategoryKind.EXPENSE),
        )
        allCategoriesFlow.value = categories

        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial

            vm.onEvent(BudgetFormEvent.SetName("Category Budget"))
            vm.onEvent(BudgetFormEvent.SetScope(BudgetScope.CATEGORIES))
            "2000".forEach { vm.onEvent(BudgetFormEvent.Digit(it)) }
            vm.onEvent(BudgetFormEvent.ToggleCategory(10L))
            vm.onEvent(BudgetFormEvent.ToggleCategory(20L))
            vm.onEvent(BudgetFormEvent.Save)

            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            assertThat(s.saved).isTrue()
            assertThat(savedBudgets).hasSize(1)
            assertThat(savedBudgets[0].scope).isEqualTo(BudgetScope.CATEGORIES)

            // setCategories should have been called with the two selected ids
            assertThat(setCategoriCalls).hasSize(1)
            assertThat(setCategoriCalls[0].second).containsExactly(10L, 20L)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `save ROLLING period persists rollingMonths and clears dates`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(BudgetFormEvent.SetName("Rolling Budget"))
            "1000".forEach { vm.onEvent(BudgetFormEvent.Digit(it)) }
            vm.onEvent(BudgetFormEvent.SetPeriod(BudgetPeriod.ROLLING))
            vm.onEvent(BudgetFormEvent.SetRollingMonths(3))
            vm.onEvent(BudgetFormEvent.Save)

            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            val budget = savedBudgets[0]
            assertThat(budget.period).isEqualTo(BudgetPeriod.ROLLING)
            assertThat(budget.rollingMonths).isEqualTo(3)
            assertThat(budget.startDate).isNull()
            assertThat(budget.endDate).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `save MONTHLY period has null rollingMonths`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(BudgetFormEvent.SetName("Monthly Budget"))
            "500".forEach { vm.onEvent(BudgetFormEvent.Digit(it)) }
            vm.onEvent(BudgetFormEvent.SetPeriod(BudgetPeriod.MONTHLY))
            vm.onEvent(BudgetFormEvent.Save)

            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            val budget = savedBudgets[0]
            assertThat(budget.rollingMonths).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `blank name shows validation error without saving`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(BudgetFormEvent.Save)

            var s = awaitItem()
            while (s.errors.isEmpty() && !s.saved) s = awaitItem()

            assertThat(s.errors).isNotEmpty()
            assertThat(s.errors[0]).contains("Name")
            assertThat(s.saved).isFalse()
            assertThat(savedBudgets).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `edit mode prefills from existing budget`() = runTest {
        val existing = BudgetEntity(
            id = 5L,
            name = "Existing Budget",
            kind = BudgetKind.SAVINGS,
            scope = BudgetScope.MANUAL,
            side = BudgetSide.INCOME,
            amountMinor = Money(300_000L), // 3000.00 in INR
            period = BudgetPeriod.MONTHLY,
        )
        savedBudgets.add(existing)
        budgetsFlow.value = listOf(existing)

        val vm = makeVm(id = 5L)
        val s = vm.state.value

        assertThat(s.id).isEqualTo(5L)
        assertThat(s.name).isEqualTo("Existing Budget")
        assertThat(s.kind).isEqualTo(BudgetKind.SAVINGS)
        assertThat(s.scope).isEqualTo(BudgetScope.MANUAL)
        assertThat(s.side).isEqualTo(BudgetSide.INCOME)
        // amount prefilled as minor units (3000.00 INR → 300000 minor) + formatted string
        assertThat(s.amount.minor).isEqualTo(300_000L)
        assertThat(s.amountText).contains("3,000")
    }

    @Test
    fun `edit mode prefills selected categories (bug #6 regression)`() = runTest {
        val existing = BudgetEntity(
            id = 7L,
            name = "Cat Budget",
            kind = BudgetKind.SPENDING,
            scope = BudgetScope.CATEGORIES,
            side = BudgetSide.EXPENSE,
            amountMinor = Money(100_000L),
            period = BudgetPeriod.MONTHLY,
        )
        savedBudgets.add(existing)
        budgetsFlow.value = listOf(existing)
        // the budget already has categories assigned
        setCategoriCalls.add(7L to listOf(10L, 20L))

        val vm = makeVm(id = 7L)
        val s = vm.state.value
        assertThat(s.selectedCategoryIds).containsExactly(10L, 20L)
    }

    @Test
    fun `toggle category adds then removes on second toggle`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(BudgetFormEvent.ToggleCategory(99L))
            val s1 = awaitItem()
            assertThat(s1.selectedCategoryIds).contains(99L)

            vm.onEvent(BudgetFormEvent.ToggleCategory(99L))
            val s2 = awaitItem()
            assertThat(s2.selectedCategoryIds).doesNotContain(99L)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `CATEGORIES scope without selected ids calls setCategories with empty list`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(BudgetFormEvent.SetName("Empty Cat Budget"))
            "100".forEach { vm.onEvent(BudgetFormEvent.Digit(it)) }
            vm.onEvent(BudgetFormEvent.SetScope(BudgetScope.CATEGORIES))
            vm.onEvent(BudgetFormEvent.Save)

            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            assertThat(setCategoriCalls).hasSize(1)
            assertThat(setCategoriCalls[0].second).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `MANUAL scope does not call setCategories`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(BudgetFormEvent.SetName("Manual Budget"))
            "500".forEach { vm.onEvent(BudgetFormEvent.Digit(it)) }
            vm.onEvent(BudgetFormEvent.SetScope(BudgetScope.MANUAL))
            vm.onEvent(BudgetFormEvent.Save)

            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            assertThat(setCategoriCalls).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
