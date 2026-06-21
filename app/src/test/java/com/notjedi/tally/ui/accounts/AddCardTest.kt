package com.notjedi.tally.ui.accounts

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.Money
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
class AddCardTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val bankAccount = AccountEntity(
        id = 1L,
        name = "HDFC Savings",
        type = AccountType.BANK,
        openingBalanceMinor = Money(100_000L),
    )

    private val nonBankAccount = AccountEntity(
        id = 2L,
        name = "Paytm Wallet",
        type = AccountType.WALLET,
        openingBalanceMinor = Money(5_000L),
    )

    private val cardsFlow = MutableStateFlow<List<CardEntity>>(emptyList())
    private val savedCards = mutableListOf<CardEntity>()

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

    private val fakeAccountRepoBankAccount = object : AccountRepository {
        override fun observeAll(): Flow<List<AccountEntity>> =
            MutableStateFlow(listOf(bankAccount))

        override fun observe(id: Long): Flow<AccountEntity?> =
            MutableStateFlow(if (id == bankAccount.id) bankAccount else null)

        override suspend fun upsert(account: AccountEntity): Long = account.id
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
    }

    private val fakeAccountRepoNonBank = object : AccountRepository {
        override fun observeAll(): Flow<List<AccountEntity>> =
            MutableStateFlow(listOf(nonBankAccount))

        override fun observe(id: Long): Flow<AccountEntity?> =
            MutableStateFlow(if (id == nonBankAccount.id) nonBankAccount else null)

        override suspend fun upsert(account: AccountEntity): Long = account.id
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
    }

    private val fakeTxnRepo = object : TransactionRepository {
        override fun observeAll() = MutableStateFlow(emptyList<com.notjedi.tally.core.db.entity.TransactionEntity>())
        override fun observeByAccount(accountId: Long) = MutableStateFlow(emptyList<com.notjedi.tally.core.db.entity.TransactionEntity>())
        override fun observeBetween(start: Long, end: Long) = MutableStateFlow(emptyList<com.notjedi.tally.core.db.entity.TransactionEntity>())
        override suspend fun save(txn: com.notjedi.tally.core.db.entity.TransactionEntity) = SaveResult.Ok(1L)
        override suspend fun delete(txn: com.notjedi.tally.core.db.entity.TransactionEntity) = Unit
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

    @Test
    fun `addCard on BANK account succeeds`() = runTest {
        val vm = AccountDetailViewModel(
            accountRepo = fakeAccountRepoBankAccount,
            cardRepo = fakeCardRepo,
            txnRepo = fakeTxnRepo,
            settingsRepo = fakeSettingsRepo,
            savedStateHandle = SavedStateHandle(mapOf("id" to 1L)),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()
            assertThat(s.canAddCard).isTrue()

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
    fun `canAddCard is false for non-BANK account`() = runTest {
        val vm = AccountDetailViewModel(
            accountRepo = fakeAccountRepoNonBank,
            cardRepo = fakeCardRepo,
            txnRepo = fakeTxnRepo,
            settingsRepo = fakeSettingsRepo,
            savedStateHandle = SavedStateHandle(mapOf("id" to 2L)),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()

            assertThat(s.canAddCard).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `adding multiple cards all appear in state`() = runTest {
        val vm = AccountDetailViewModel(
            accountRepo = fakeAccountRepoBankAccount,
            cardRepo = fakeCardRepo,
            txnRepo = fakeTxnRepo,
            settingsRepo = fakeSettingsRepo,
            savedStateHandle = SavedStateHandle(mapOf("id" to 1L)),
        )

        vm.state.test {
            var s = awaitItem()
            while (s.loading) s = awaitItem()

            vm.addCard("1234", CardNetwork.VISA)
            s = awaitItem()
            assertThat(s.cards).hasSize(1)

            vm.addCard("5678", CardNetwork.MASTERCARD)
            s = awaitItem()
            assertThat(s.cards).hasSize(2)
            assertThat(s.cards.map { it.last4 }).containsExactly("1234", "5678")
            cancelAndIgnoreRemainingEvents()
        }
    }
}
