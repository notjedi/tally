package com.notjedi.tally.ui.accounts

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.CardRepository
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@OptIn(ExperimentalCoroutinesApi::class)
class AccountDetailViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val now = System.currentTimeMillis()

    private val bankAccount = AccountEntity(
        id = 1L,
        name = "HDFC Savings",
        type = AccountType.BANK,
        openingBalanceMinor = Money(100_000L),
        color = 0xFF2196F3.toInt(),
    )

    private val accountFlow = MutableStateFlow<AccountEntity?>(bankAccount)
    private val txnsFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())
    private val cardsFlow = MutableStateFlow<List<CardEntity>>(emptyList())

    private val savedCards = mutableListOf<CardEntity>()

    private val fakeAccountRepo = object : AccountRepository {
        override fun observeAll(): Flow<List<AccountEntity>> =
            MutableStateFlow(listOf(bankAccount))

        override fun observe(id: Long): Flow<AccountEntity?> = accountFlow

        override suspend fun upsert(account: AccountEntity): Long = account.id
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
    }

    private val fakeCardRepo = object : CardRepository {
        override fun observeByAccount(accountId: Long) = cardsFlow

        override suspend fun add(card: CardEntity, account: AccountEntity): SaveResult {
            if (account.type != AccountType.BANK) {
                return SaveResult.Invalid(listOf(ValidationError.CardRequiresBankAccount))
            }
            val id = (savedCards.size + 1).toLong()
            val saved = card.copy(id = id)
            savedCards.add(saved)
            cardsFlow.value = savedCards.toList()
            return SaveResult.Ok(id)
        }

        override suspend fun delete(card: CardEntity) {
            savedCards.removeIf { it.id == card.id }
            cardsFlow.value = savedCards.toList()
        }
    }

    private val fakeTxnRepo = object : TransactionRepository {
        override fun observeAll() = txnsFlow
        override fun observeByAccount(accountId: Long) = txnsFlow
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
        savedCards.clear()
    }

    private fun makeVm(id: Long = 1L) = AccountDetailViewModel(
        accountRepo = fakeAccountRepo,
        cardRepo = fakeCardRepo,
        txnRepo = fakeTxnRepo,
        settingsRepo = fakeSettingsRepo,
        savedStateHandle = SavedStateHandle(mapOf("id" to id)),
    )

    @Test
    fun `state loads account info`() = runTest {
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()

            assertThat(s.name).isEqualTo("HDFC Savings")
            assertThat(s.type).isEqualTo(AccountType.BANK)
            assertThat(s.balanceText).contains("1,000")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `canAddCard is true for BANK account`() = runTest {
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()

            assertThat(s.canAddCard).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `canAddCard is false for non-BANK account`() = runTest {
        accountFlow.value = bankAccount.copy(type = AccountType.CREDIT_CARD)
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()

            assertThat(s.canAddCard).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `addCard on BANK account succeeds and card appears in state`() = runTest {
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()

            vm.addCard("1234", CardNetwork.VISA)
            s = awaitItem()
            assertThat(s.cards).hasSize(1)
            assertThat(s.cards[0].last4).isEqualTo("1234")
            assertThat(s.cards[0].network).isEqualTo(CardNetwork.VISA)
            assertThat(s.cardErrors).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `transactions appear in state`() = runTest {
        val vm = makeVm()
        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()

            txnsFlow.value = listOf(
                TransactionEntity(
                    id = 1L,
                    type = TxnType.EXPENSE,
                    amountMinor = Money(5000L),
                    accountId = 1L,
                    timestamp = now,
                    merchant = "Swiggy",
                    createdAt = now,
                    updatedAt = now,
                ),
            )
            s = awaitItem()
            assertThat(s.transactions).hasSize(1)
            assertThat(s.transactions[0].merchant).isEqualTo("Swiggy")
            assertThat(s.transactions[0].type).isEqualTo(TxnType.EXPENSE)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
