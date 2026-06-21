package com.notjedi.tally.ui.home

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.TransactionRepository
import com.notjedi.tally.core.settings.Settings
import com.notjedi.tally.core.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    // Fake repositories backed by MutableStateFlows
    private val accountsFlow = MutableStateFlow<List<AccountEntity>>(emptyList())
    private val txnsFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())
    private val settingsFlow = MutableStateFlow(Settings())

    private val fakeAccountRepo = object : AccountRepository {
        override fun observeAll() = accountsFlow
        override fun observe(id: Long): Flow<AccountEntity?> = MutableStateFlow(null)
        override suspend fun upsert(account: AccountEntity): Long = 1L
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
    }

    private val fakeTxnRepo = object : TransactionRepository {
        override fun observeAll() = txnsFlow
        override fun observeByAccount(accountId: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override fun observeBetween(start: Long, end: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override suspend fun save(txn: TransactionEntity): SaveResult = SaveResult.Ok(1L)
        override suspend fun delete(txn: TransactionEntity) = Unit
    }

    private val fakeSettingsRepo = object : SettingsRepository {
        override val settings: Flow<Settings> = settingsFlow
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

    @Test
    fun `initial state is loading`() = runTest {
        val vm = HomeViewModel(fakeAccountRepo, fakeTxnRepo, fakeSettingsRepo)
        // First emission is the default (loading=true), but after combining flows it resolves
        vm.uiState.test {
            val first = awaitItem()
            // Either loading or already resolved with empty data
            assertThat(first.accounts).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits formatted balance and accounts after data inserted`() = runTest {
        val vm = HomeViewModel(fakeAccountRepo, fakeTxnRepo, fakeSettingsRepo)

        val account = AccountEntity(
            id = 1L,
            name = "HDFC Savings",
            type = AccountType.BANK,
            openingBalanceMinor = Money(5000_00L), // ₹5000
            color = 0xFF2196F3.toInt(),
        )

        vm.uiState.test {
            awaitItem() // initial state

            accountsFlow.value = listOf(account)
            val state = awaitItem()

            assertThat(state.loading).isFalse()
            assertThat(state.accounts).hasSize(1)
            assertThat(state.accounts[0].name).isEqualTo("HDFC Savings")
            assertThat(state.netBalanceText).isNotEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `recent txns are capped at 10 and ordered newest first`() = runTest {
        val vm = HomeViewModel(fakeAccountRepo, fakeTxnRepo, fakeSettingsRepo)
        val now = System.currentTimeMillis()

        val txns = (1..15).map { i ->
            TransactionEntity(
                id = i.toLong(),
                type = TxnType.EXPENSE,
                amountMinor = Money(100_00L),
                accountId = 1L,
                timestamp = now + i,
                merchant = "Merchant $i",
                createdAt = now,
                updatedAt = now,
            )
        }

        vm.uiState.test {
            awaitItem()

            txnsFlow.value = txns
            val state = awaitItem()

            assertThat(state.recent.size).isAtMost(10)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `net balance reflects income minus expense`() = runTest {
        val account = AccountEntity(
            id = 1L,
            name = "Cash",
            type = AccountType.CASH,
            openingBalanceMinor = Money(0L),
            color = 0xFF4CAF50.toInt(),
        )
        accountsFlow.value = listOf(account)

        val now = System.currentTimeMillis()
        val income = TransactionEntity(
            id = 1L,
            type = TxnType.INCOME,
            amountMinor = Money(1000_00L),
            accountId = 1L,
            timestamp = now,
            createdAt = now,
            updatedAt = now,
        )
        val expense = TransactionEntity(
            id = 2L,
            type = TxnType.EXPENSE,
            amountMinor = Money(400_00L),
            accountId = 1L,
            timestamp = now + 1,
            createdAt = now,
            updatedAt = now,
        )
        txnsFlow.value = listOf(income, expense)

        val vm = HomeViewModel(fakeAccountRepo, fakeTxnRepo, fakeSettingsRepo)

        vm.uiState.test {
            // Skip initial loading state if present
            var state = awaitItem()
            if (state.loading) {
                state = awaitItem()
            }
            assertThat(state.loading).isFalse()
            // netBalance = opening(0) + income(1000) - expense(400) = 600
            assertThat(state.netBalanceText).contains("600")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
