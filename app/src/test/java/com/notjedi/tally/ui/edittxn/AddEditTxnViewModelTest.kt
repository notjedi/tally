package com.notjedi.tally.ui.edittxn

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.repository.CategoryRepository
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
class AddEditTxnViewModelTest {

    // Use UnconfinedTestDispatcher so coroutines run eagerly
    private val testDispatcher = UnconfinedTestDispatcher()

    private val now = System.currentTimeMillis()

    private val account1 = AccountEntity(
        id = 1L, name = "HDFC", type = AccountType.BANK,
        openingBalanceMinor = Money(0L), color = 0xFF2196F3.toInt()
    )
    private val account2 = AccountEntity(
        id = 2L, name = "SBI", type = AccountType.BANK,
        openingBalanceMinor = Money(0L), color = 0xFF4CAF50.toInt()
    )

    private val savedTxns = mutableListOf<TransactionEntity>()
    private val txnsFlow = MutableStateFlow<List<TransactionEntity>>(emptyList())
    private val accountsFlow = MutableStateFlow<List<AccountEntity>>(listOf(account1, account2))

    private val fakeTxnRepo = object : TransactionRepository {
        override fun observeAll() = txnsFlow
        override fun observeByAccount(accountId: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override fun observeBetween(start: Long, end: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override suspend fun save(txn: TransactionEntity): SaveResult {
            savedTxns.add(txn)
            txnsFlow.value = savedTxns.toList()
            return SaveResult.Ok(savedTxns.size.toLong())
        }
        override suspend fun delete(txn: TransactionEntity) {
            savedTxns.remove(txn)
            txnsFlow.value = savedTxns.toList()
        }
    }

    // Repo that simulates transfer-to-same-account validation failure
    private val validatingTxnRepo = object : TransactionRepository {
        override fun observeAll() = txnsFlow
        override fun observeByAccount(accountId: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override fun observeBetween(start: Long, end: Long) = MutableStateFlow(emptyList<TransactionEntity>())
        override suspend fun save(txn: TransactionEntity): SaveResult {
            if (txn.type == TxnType.TRANSFER && txn.accountId == txn.toAccountId) {
                return SaveResult.Invalid(listOf(ValidationError.TransferToSameAccount))
            }
            savedTxns.add(txn)
            return SaveResult.Ok(savedTxns.size.toLong())
        }
        override suspend fun delete(txn: TransactionEntity) = Unit
    }

    private val fakeAccountRepo = object : AccountRepository {
        override fun observeAll() = accountsFlow
        override fun observe(id: Long): Flow<AccountEntity?> = MutableStateFlow(
            listOf(account1, account2).firstOrNull { it.id == id }
        )
        override suspend fun upsert(account: AccountEntity): Long = 1L
        override suspend fun setArchived(id: Long, archived: Boolean) = Unit
    }

    private val fakeCategoryRepo = object : CategoryRepository {
        override fun observeTopLevel() = MutableStateFlow(emptyList<CategoryEntity>())
        override fun observeChildren(parentId: Long) = MutableStateFlow(emptyList<CategoryEntity>())
        override suspend fun upsert(category: CategoryEntity): SaveResult = SaveResult.Ok(1L)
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
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        savedTxns.clear()
    }

    private fun makeVm(id: Long = 0L, txnRepo: TransactionRepository = fakeTxnRepo) =
        AddEditTxnViewModel(
            txnRepo = txnRepo,
            accountRepo = fakeAccountRepo,
            categoryRepo = fakeCategoryRepo,
            settingsRepo = fakeSettingsRepo,
            savedStateHandle = SavedStateHandle(mapOf("id" to id)),
        )

    @Test
    fun `initial state has default expense type and zero amount`() = runTest {
        val vm = makeVm()
        val s = vm.state.value
        assertThat(s.type).isEqualTo(TxnType.EXPENSE)
        assertThat(s.amount.minor).isEqualTo(0L)
        assertThat(s.saved).isFalse()
    }

    @Test
    fun `digit events build correct amount`() = runTest {
        val vm = makeVm()
        vm.onEvent(AddEditTxnEvent.Digit('4'))
        vm.onEvent(AddEditTxnEvent.Digit('2'))
        vm.onEvent(AddEditTxnEvent.Digit('0'))
        assertThat(vm.state.value.amount.minor).isEqualTo(420L)
    }

    @Test
    fun `save expense with amount and account saves and sets saved=true`() = runTest {
        val vm = makeVm()
        vm.state.test {
            awaitItem() // initial

            vm.onEvent(AddEditTxnEvent.Digit('4'))
            vm.onEvent(AddEditTxnEvent.Digit('2'))
            vm.onEvent(AddEditTxnEvent.Digit('0'))
            vm.onEvent(AddEditTxnEvent.SetAccount(1L))
            vm.onEvent(AddEditTxnEvent.Save)

            // Drain until we find saved=true
            var s = awaitItem()
            while (!s.saved) s = awaitItem()
            assertThat(s.saved).isTrue()
            assertThat(savedTxns).hasSize(1)
            assertThat(savedTxns[0].type).isEqualTo(TxnType.EXPENSE)
            assertThat(savedTxns[0].amountMinor.minor).isEqualTo(420L)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `transfer to same account produces error`() = runTest {
        val vm = makeVm(txnRepo = validatingTxnRepo)
        vm.state.test {
            awaitItem() // initial

            vm.onEvent(AddEditTxnEvent.Digit('5'))
            vm.onEvent(AddEditTxnEvent.SetType(TxnType.TRANSFER))
            vm.onEvent(AddEditTxnEvent.SetAccount(1L))
            vm.onEvent(AddEditTxnEvent.SetToAccount(1L)) // same!
            vm.onEvent(AddEditTxnEvent.Save)

            // Drain until errors populated
            var s = awaitItem()
            while (s.errors.isEmpty() && !s.saved) s = awaitItem()
            assertThat(s.errors).isNotEmpty()
            assertThat(s.errors[0]).contains("Destination must differ")
            assertThat(s.saved).isFalse()

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `backspace reduces amount`() = runTest {
        val vm = makeVm()
        vm.onEvent(AddEditTxnEvent.Digit('9'))
        vm.onEvent(AddEditTxnEvent.Digit('5'))
        assertThat(vm.state.value.amount.minor).isEqualTo(95L)

        vm.onEvent(AddEditTxnEvent.Backspace)
        assertThat(vm.state.value.amount.minor).isEqualTo(9L)
    }

    @Test
    fun `edit mode prefills state from existing txn`() = runTest {
        val existingTxn = TransactionEntity(
            id = 99L,
            type = TxnType.INCOME,
            amountMinor = Money(5000L),
            accountId = 1L,
            timestamp = now,
            createdAt = now,
            updatedAt = now,
        )
        txnsFlow.value = listOf(existingTxn)

        val vm = makeVm(id = 99L)

        // With UnconfinedTestDispatcher the init block runs synchronously
        val s = vm.state.value
        assertThat(s.id).isEqualTo(99L)
        assertThat(s.type).isEqualTo(TxnType.INCOME)
        assertThat(s.amount.minor).isEqualTo(5000L)
        assertThat(s.accountId).isEqualTo(1L)
    }

    @Test
    fun `transfer entity clears categoryId`() = runTest {
        val vm = makeVm()
        vm.onEvent(AddEditTxnEvent.SetType(TxnType.TRANSFER))
        vm.onEvent(AddEditTxnEvent.SetAccount(1L))
        vm.onEvent(AddEditTxnEvent.SetToAccount(2L))
        vm.onEvent(AddEditTxnEvent.Digit('1'))
        vm.onEvent(AddEditTxnEvent.Save)

        // advance coroutines
        assertThat(savedTxns).isNotEmpty()
        assertThat(savedTxns[0].categoryId).isNull()
        assertThat(savedTxns[0].toAccountId).isEqualTo(2L)
    }

    @Test
    fun `expense entity clears toAccountId`() = runTest {
        val vm = makeVm()
        // Set transfer first, then switch back to expense
        vm.onEvent(AddEditTxnEvent.SetType(TxnType.TRANSFER))
        vm.onEvent(AddEditTxnEvent.SetToAccount(2L))
        vm.onEvent(AddEditTxnEvent.SetType(TxnType.EXPENSE))
        vm.onEvent(AddEditTxnEvent.SetAccount(1L))
        vm.onEvent(AddEditTxnEvent.Digit('5'))
        vm.onEvent(AddEditTxnEvent.Save)

        assertThat(savedTxns).isNotEmpty()
        assertThat(savedTxns[0].toAccountId).isNull()
    }
}
