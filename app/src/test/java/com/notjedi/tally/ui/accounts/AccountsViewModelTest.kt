package com.notjedi.tally.ui.accounts

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.repository.AccountRepository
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
class AccountsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val accountsFlow = MutableStateFlow<List<AccountEntity>>(emptyList())

    private val fakeAccountRepo = object : AccountRepository {
        override fun observeAll() = accountsFlow
        override fun observe(id: Long): Flow<AccountEntity?> =
            MutableStateFlow(null)

        override suspend fun upsert(account: AccountEntity): Long = account.id
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
    }

    private val txnsFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())
    private val fakeTxnRepo = object : TransactionRepository {
        override fun observeAll(): Flow<List<TransactionEntity>> = txnsFlow
        override fun observeByAccount(accountId: Long): Flow<List<TransactionEntity>> = txnsFlow
        override fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>> = txnsFlow
        override suspend fun save(txn: TransactionEntity): SaveResult = SaveResult.Ok(txn.id)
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

    private fun makeVm() = AccountsViewModel(
        accountRepo = fakeAccountRepo,
        txnRepo = fakeTxnRepo,
        settingsRepo = fakeSettingsRepo,
    )

    @Test
    fun `empty state has no accounts`() = runTest {
        val vm = makeVm()
        vm.state.test {
            val s = awaitItem()
            assertThat(s.assets).isEmpty()
            assertThat(s.liabilities).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `bank account appears in assets`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial loading

            accountsFlow.value = listOf(
                AccountEntity(
                    id = 1L,
                    name = "HDFC Savings",
                    type = AccountType.BANK,
                    openingBalanceMinor = Money(100_000L),
                ),
            )
            val s = awaitItem()
            assertThat(s.assets).hasSize(1)
            assertThat(s.assets[0].name).isEqualTo("HDFC Savings")
            assertThat(s.liabilities).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `credit card appears in liabilities`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            accountsFlow.value = listOf(
                AccountEntity(
                    id = 2L,
                    name = "HDFC Credit",
                    type = AccountType.CREDIT_CARD,
                    openingBalanceMinor = Money(50_000L),
                ),
            )
            val s = awaitItem()
            assertThat(s.assets).isEmpty()
            assertThat(s.liabilities).hasSize(1)
            assertThat(s.liabilities[0].name).isEqualTo("HDFC Credit")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `archived accounts are excluded`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            accountsFlow.value = listOf(
                AccountEntity(
                    id = 1L,
                    name = "Active",
                    type = AccountType.BANK,
                    openingBalanceMinor = Money(1000L),
                    archived = false,
                ),
                AccountEntity(
                    id = 2L,
                    name = "Archived",
                    type = AccountType.BANK,
                    openingBalanceMinor = Money(5000L),
                    archived = true,
                ),
            )
            val s = awaitItem()
            assertThat(s.assets).hasSize(1)
            assertThat(s.assets[0].name).isEqualTo("Active")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `net worth is assets minus liabilities`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            accountsFlow.value = listOf(
                AccountEntity(
                    id = 1L,
                    name = "Savings",
                    type = AccountType.BANK,
                    openingBalanceMinor = Money(100_000L), // ₹1000.00
                ),
                AccountEntity(
                    id = 2L,
                    name = "Credit",
                    type = AccountType.CREDIT_CARD,
                    openingBalanceMinor = Money(30_000L), // ₹300.00
                ),
            )
            val s = awaitItem()
            // Net worth = 1000.00 - 300.00 = 700.00; in minor = 70000
            assertThat(s.netWorthText).contains("700")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `cash and wallet appear in assets`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            accountsFlow.value = listOf(
                AccountEntity(
                    id = 1L,
                    name = "Cash",
                    type = AccountType.CASH,
                    openingBalanceMinor = Money(5000L),
                ),
                AccountEntity(
                    id = 2L,
                    name = "Paytm",
                    type = AccountType.WALLET,
                    openingBalanceMinor = Money(2000L),
                ),
            )
            val s = awaitItem()
            assertThat(s.assets).hasSize(2)
            assertThat(s.liabilities).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
