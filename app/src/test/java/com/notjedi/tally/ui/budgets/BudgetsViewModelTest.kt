package com.notjedi.tally.ui.budgets

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.BudgetEntity
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.repository.BudgetRepository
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

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val budgetsFlow = MutableStateFlow<List<BudgetEntity>>(emptyList())

    private val fakeBudgetRepo = object : BudgetRepository {
        override fun observeAll(): Flow<List<BudgetEntity>> = budgetsFlow
        override suspend fun upsert(budget: BudgetEntity): Long = budget.id
        override suspend fun setCategories(budgetId: Long, categoryIds: List<Long>) = Unit
        override suspend fun categoryIdsFor(budgetId: Long): List<Long> = emptyList()
        override suspend fun tagTransaction(transactionId: Long, budgetId: Long, included: Boolean) = Unit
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
    }

    private fun makeVm() = BudgetsViewModel(
        budgetRepo = fakeBudgetRepo,
        settingsRepo = fakeSettingsRepo,
    )

    @Test
    fun `empty state has no items`() = runTest {
        val vm = makeVm()
        vm.state.test {
            val s = awaitItem()
            assertThat(s.items).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `budget appears in list with correct subtitle format`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial loading state

            budgetsFlow.value = listOf(
                BudgetEntity(
                    id = 1L,
                    name = "Groceries",
                    kind = BudgetKind.SPENDING,
                    scope = BudgetScope.ALL,
                    side = BudgetSide.EXPENSE,
                    amountMinor = Money(500_000L),
                    period = BudgetPeriod.MONTHLY,
                ),
            )
            val s = awaitItem()
            assertThat(s.items).hasSize(1)
            assertThat(s.items[0].name).isEqualTo("Groceries")
            assertThat(s.items[0].subtitle).isEqualTo("SPENDING · MONTHLY · ALL")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `archived budgets are excluded`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            budgetsFlow.value = listOf(
                BudgetEntity(
                    id = 1L,
                    name = "Active",
                    kind = BudgetKind.SPENDING,
                    scope = BudgetScope.ALL,
                    amountMinor = Money(100_000L),
                    period = BudgetPeriod.MONTHLY,
                    archived = false,
                ),
                BudgetEntity(
                    id = 2L,
                    name = "Archived",
                    kind = BudgetKind.SAVINGS,
                    scope = BudgetScope.ALL,
                    amountMinor = Money(200_000L),
                    period = BudgetPeriod.MONTHLY,
                    archived = true,
                ),
            )
            val s = awaitItem()
            assertThat(s.items).hasSize(1)
            assertThat(s.items[0].name).isEqualTo("Active")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `amount is formatted using currency formatter`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            budgetsFlow.value = listOf(
                BudgetEntity(
                    id = 1L,
                    name = "Food",
                    kind = BudgetKind.SPENDING,
                    scope = BudgetScope.CATEGORIES,
                    amountMinor = Money(500_000L), // INR 5000.00
                    period = BudgetPeriod.ROLLING,
                    rollingMonths = 3,
                ),
            )
            val s = awaitItem()
            assertThat(s.items).hasSize(1)
            // Default settings = INR; 500000 minor = ₹5,000.00
            assertThat(s.items[0].amountText).contains("5,000")
            assertThat(s.items[0].subtitle).isEqualTo("SPENDING · ROLLING · CATEGORIES")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `multiple budgets all appear`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            budgetsFlow.value = listOf(
                BudgetEntity(
                    id = 1L, name = "Budget A",
                    kind = BudgetKind.SPENDING, scope = BudgetScope.ALL,
                    amountMinor = Money(100_000L), period = BudgetPeriod.MONTHLY,
                ),
                BudgetEntity(
                    id = 2L, name = "Budget B",
                    kind = BudgetKind.SAVINGS, scope = BudgetScope.MANUAL,
                    amountMinor = Money(200_000L), period = BudgetPeriod.CUSTOM,
                ),
            )
            val s = awaitItem()
            assertThat(s.items).hasSize(2)
            assertThat(s.items.map { it.name }).containsExactly("Budget A", "Budget B")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
