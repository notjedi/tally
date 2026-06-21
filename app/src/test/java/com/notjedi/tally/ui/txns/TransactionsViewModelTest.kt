package com.notjedi.tally.ui.txns

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.TransactionRepository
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
class TransactionsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val now = System.currentTimeMillis()

    private val txnsFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())

    private val fakeTxnRepo = object : TransactionRepository {
        override fun observeAll() = txnsFlow
        override fun observeByAccount(accountId: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override fun observeBetween(start: Long, end: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override suspend fun save(txn: TransactionEntity): SaveResult = SaveResult.Ok(1L)
        override suspend fun delete(txn: TransactionEntity) = Unit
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

    private fun makeVm() = TransactionsViewModel(
        txnRepo = fakeTxnRepo,
        settingsRepo = fakeSettingsRepo,
    )

    private fun txn(id: Long, type: TxnType, merchant: String?, note: String?) = TransactionEntity(
        id = id,
        type = type,
        amountMinor = Money(1000L),
        accountId = 1L,
        timestamp = now + id,
        merchant = merchant,
        note = note,
        createdAt = now,
        updatedAt = now,
    )

    @Test
    fun `empty state has no items`() = runTest {
        val vm = makeVm()
        vm.state.test {
            val s = awaitItem()
            assertThat(s.items).isEmpty()
            assertThat(s.query).isEmpty()
            assertThat(s.typeFilter).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `all transactions are shown without filter`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial empty

            txnsFlow.value = listOf(
                txn(1L, TxnType.EXPENSE, "Swiggy", null),
                txn(2L, TxnType.INCOME, "Salary", null),
                txn(3L, TxnType.TRANSFER, null, "transfer"),
            )
            val s = awaitItem()
            assertThat(s.items).hasSize(3)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `search by merchant filters correctly`() = runTest {
        val vm = makeVm()
        txnsFlow.value = listOf(
            txn(1L, TxnType.EXPENSE, "Swiggy", null),
            txn(2L, TxnType.EXPENSE, "Zomato", null),
            txn(3L, TxnType.INCOME, "Salary", null),
        )

        vm.state.test {
            // Wait until items are loaded
            var s = awaitItem()
            while (s.items.size < 3) s = awaitItem()

            vm.onEvent(TransactionsEvent.SetQuery("swi"))
            s = awaitItem()
            assertThat(s.items).hasSize(1)
            assertThat(s.items[0].merchant).isEqualTo("Swiggy")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `search by note filters correctly`() = runTest {
        val vm = makeVm()
        txnsFlow.value = listOf(
            txn(1L, TxnType.EXPENSE, null, "lunch at cafe"),
            txn(2L, TxnType.EXPENSE, null, "dinner"),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.items.size < 2) s = awaitItem()

            vm.onEvent(TransactionsEvent.SetQuery("cafe"))
            s = awaitItem()
            assertThat(s.items).hasSize(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `search is case-insensitive`() = runTest {
        val vm = makeVm()
        txnsFlow.value = listOf(
            txn(1L, TxnType.EXPENSE, "Swiggy", null),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.items.isEmpty()) s = awaitItem()

            vm.onEvent(TransactionsEvent.SetQuery("SWIGGY"))
            s = awaitItem()
            assertThat(s.items).hasSize(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `type filter narrows to expense`() = runTest {
        val vm = makeVm()
        txnsFlow.value = listOf(
            txn(1L, TxnType.EXPENSE, "Swiggy", null),
            txn(2L, TxnType.INCOME, "Salary", null),
            txn(3L, TxnType.TRANSFER, null, "transfer"),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.items.size < 3) s = awaitItem()

            vm.onEvent(TransactionsEvent.SetTypeFilter(TxnType.EXPENSE))
            s = awaitItem()
            assertThat(s.items).hasSize(1)
            assertThat(s.items[0].type).isEqualTo(TxnType.EXPENSE)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `type filter null shows all`() = runTest {
        val vm = makeVm()
        txnsFlow.value = listOf(
            txn(1L, TxnType.EXPENSE, "Swiggy", null),
            txn(2L, TxnType.INCOME, "Salary", null),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.items.size < 2) s = awaitItem()

            vm.onEvent(TransactionsEvent.SetTypeFilter(TxnType.INCOME))
            s = awaitItem()
            assertThat(s.items).hasSize(1)

            vm.onEvent(TransactionsEvent.SetTypeFilter(null))
            s = awaitItem()
            assertThat(s.items).hasSize(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `search and type filter combine`() = runTest {
        val vm = makeVm()
        txnsFlow.value = listOf(
            txn(1L, TxnType.EXPENSE, "Swiggy", null),
            txn(2L, TxnType.EXPENSE, "Zomato", null),
            txn(3L, TxnType.INCOME, "Swiggy Promo", null),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.items.size < 3) s = awaitItem()

            vm.onEvent(TransactionsEvent.SetQuery("swiggy"))
            s = awaitItem()
            // 2 match "swiggy" (Swiggy expense + Swiggy Promo income)
            assertThat(s.items).hasSize(2)

            vm.onEvent(TransactionsEvent.SetTypeFilter(TxnType.EXPENSE))
            s = awaitItem()
            assertThat(s.items).hasSize(1)
            assertThat(s.items[0].merchant).isEqualTo("Swiggy")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
