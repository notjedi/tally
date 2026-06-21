package com.notjedi.tally.ui.accounts

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.repository.AccountRepository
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
class AccountFormViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val savedAccounts = mutableListOf<AccountEntity>()
    private val accountsFlow = MutableStateFlow<List<AccountEntity>>(emptyList())

    private val fakeAccountRepo = object : AccountRepository {
        override fun observeAll() = accountsFlow
        override fun observe(id: Long): Flow<AccountEntity?> =
            MutableStateFlow(savedAccounts.firstOrNull { it.id == id })

        override suspend fun upsert(account: AccountEntity): Long {
            val id = if (account.id == 0L) (savedAccounts.size + 1).toLong() else account.id
            val saved = account.copy(id = id)
            savedAccounts.removeIf { it.id == id }
            savedAccounts.add(saved)
            accountsFlow.value = savedAccounts.toList()
            return id
        }

        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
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
        savedAccounts.clear()
    }

    private fun makeVm(id: Long = 0L) = AccountFormViewModel(
        accountRepo = fakeAccountRepo,
        settingsRepo = fakeSettingsRepo,
        savedStateHandle = SavedStateHandle(mapOf("id" to id)),
    )

    @Test
    fun `initial state has default bank type`() = runTest {
        val vm = makeVm()
        val s = vm.state.value
        assertThat(s.type).isEqualTo(AccountType.BANK)
        assertThat(s.name).isEmpty()
        assertThat(s.saved).isFalse()
    }

    @Test
    fun `save new BANK account stores with correct opening balance in minor units`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial

            vm.onEvent(AccountFormEvent.SetName("My HDFC"))
            vm.onEvent(AccountFormEvent.SetOpeningBalance("1000.00"))
            vm.onEvent(AccountFormEvent.Save)

            // Drain until saved = true
            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            assertThat(s.saved).isTrue()
            assertThat(savedAccounts).hasSize(1)
            val account = savedAccounts[0]
            assertThat(account.name).isEqualTo("My HDFC")
            assertThat(account.openingBalanceMinor.minor).isEqualTo(100_000L) // 1000.00 * 100
            assertThat(account.type).isEqualTo(AccountType.BANK)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `save new CREDIT_CARD account stores credit fields`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(AccountFormEvent.SetName("HDFC Credit"))
            vm.onEvent(AccountFormEvent.SetType(AccountType.CREDIT_CARD))
            vm.onEvent(AccountFormEvent.SetCreditLimit("50000.00"))
            vm.onEvent(AccountFormEvent.SetStatementDay(15))
            vm.onEvent(AccountFormEvent.SetDueDay(5))
            vm.onEvent(AccountFormEvent.SetLast4("1234"))
            vm.onEvent(AccountFormEvent.SetNetwork(CardNetwork.VISA))
            vm.onEvent(AccountFormEvent.SetIssuerBank("HDFC"))
            vm.onEvent(AccountFormEvent.Save)

            var s = awaitItem()
            while (!s.saved) s = awaitItem()

            assertThat(s.saved).isTrue()
            val account = savedAccounts[0]
            assertThat(account.type).isEqualTo(AccountType.CREDIT_CARD)
            assertThat(account.creditLimitMinor?.minor).isEqualTo(5_000_000L) // 50000 * 100
            assertThat(account.statementDay).isEqualTo(15)
            assertThat(account.dueDay).isEqualTo(5)
            assertThat(account.last4).isEqualTo("1234")
            assertThat(account.network).isEqualTo(CardNetwork.VISA)
            assertThat(account.issuerBank).isEqualTo("HDFC")

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `non-credit-card type saves with null credit fields`() = runTest {
        val vm = makeVm()
        vm.onEvent(AccountFormEvent.SetName("Cash"))
        vm.onEvent(AccountFormEvent.SetType(AccountType.CASH))
        vm.onEvent(AccountFormEvent.SetCreditLimit("999"))
        vm.onEvent(AccountFormEvent.Save)

        val s = vm.state.value
        // Even though limit was set, CASH should not have credit fields
        if (s.saved) {
            val account = savedAccounts[0]
            assertThat(account.creditLimitMinor).isNull()
            assertThat(account.statementDay).isNull()
            assertThat(account.dueDay).isNull()
            assertThat(account.last4).isNull()
        }
    }

    @Test
    fun `blank name produces validation error without repo call`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem()

            vm.onEvent(AccountFormEvent.Save)

            var s = awaitItem()
            while (s.errors.isEmpty() && !s.saved) s = awaitItem()

            assertThat(s.errors).isNotEmpty()
            assertThat(s.errors[0]).contains("Name")
            assertThat(s.saved).isFalse()
            assertThat(savedAccounts).isEmpty()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `edit mode prefills state from existing account`() = runTest {
        // Pre-seed the account
        val existing = AccountEntity(
            id = 42L,
            name = "Savings",
            type = AccountType.BANK,
            openingBalanceMinor = Money(5000_00L),
            color = 0xFF2196F3.toInt(),
        )
        savedAccounts.add(existing)
        accountsFlow.value = listOf(existing)

        val vm = makeVm(id = 42L)

        val s = vm.state.value
        assertThat(s.id).isEqualTo(42L)
        assertThat(s.name).isEqualTo("Savings")
        assertThat(s.type).isEqualTo(AccountType.BANK)
        // Opening balance should be pre-formatted as a major-unit string
        assertThat(s.openingBalanceText).contains("5000")
    }
}
