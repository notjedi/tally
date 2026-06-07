package com.notjedi.tally.core.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.TallyDatabase
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TransactionRepositoryTest {
    private lateinit var db: TallyDatabase
    private lateinit var txnRepo: TransactionRepository

    private var bankId1 = 0L
    private var bankId2 = 0L

    @Before fun setup() = runTest {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TallyDatabase::class.java,
        ).allowMainThreadQueries().build()
        txnRepo = TransactionRepositoryImpl(db.transactionDao(), db.accountDao(), db.cardDao())
        bankId1 = db.accountDao().insert(AccountEntity(name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
        bankId2 = db.accountDao().insert(AccountEntity(name = "Axis", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
    }

    @After fun tearDown() = db.close()

    @Test fun saveValidExpenseReturnsOkAndAppearsInObserveAll() = runTest {
        val txn = TransactionEntity(
            type = TxnType.EXPENSE,
            amountMinor = Money(500),
            accountId = bankId1,
            timestamp = 1000L,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val result = txnRepo.save(txn)
        assertThat(result).isInstanceOf(SaveResult.Ok::class.java)
        val id = (result as SaveResult.Ok).id
        assertThat(id).isGreaterThan(0L)
        txnRepo.observeAll().test {
            val list = awaitItem()
            assertThat(list).hasSize(1)
            assertThat(list[0].id).isEqualTo(id)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun saveTransferToSameAccountReturnsInvalid() = runTest {
        val txn = TransactionEntity(
            type = TxnType.TRANSFER,
            amountMinor = Money(100),
            accountId = bankId1,
            toAccountId = bankId1, // same account
            timestamp = 1000L,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val result = txnRepo.save(txn)
        assertThat(result).isInstanceOf(SaveResult.Invalid::class.java)
        assertThat((result as SaveResult.Invalid).errors).contains(ValidationError.TransferToSameAccount)
        // nothing persisted
        txnRepo.observeAll().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun saveWithCardFromAnotherAccountReturnsInvalid() = runTest {
        // Card belongs to bankId2
        val cardId = db.cardDao().insert(CardEntity(accountId = bankId2, last4 = "9999", network = CardNetwork.VISA))
        val txn = TransactionEntity(
            type = TxnType.EXPENSE,
            amountMinor = Money(200),
            accountId = bankId1, // txn on bank1 but card belongs to bank2
            cardId = cardId,
            timestamp = 2000L,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val result = txnRepo.save(txn)
        assertThat(result).isInstanceOf(SaveResult.Invalid::class.java)
        assertThat((result as SaveResult.Invalid).errors).contains(ValidationError.CardAccountMismatch)
    }

    @Test fun saveWithUnknownAccountReturnsInvalid() = runTest {
        val txn = TransactionEntity(
            type = TxnType.EXPENSE,
            amountMinor = Money(100),
            accountId = 9999L, // does not exist
            timestamp = 1000L,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val result = txnRepo.save(txn)
        assertThat(result).isInstanceOf(SaveResult.Invalid::class.java)
        assertThat((result as SaveResult.Invalid).errors).contains(ValidationError.UnknownAccount)
    }

    @Test fun observeByAccountFiltersCorrectly() = runTest {
        txnRepo.save(TransactionEntity(type = TxnType.EXPENSE, amountMinor = Money(100), accountId = bankId1, timestamp = 100L, createdAt = 0L, updatedAt = 0L))
        txnRepo.save(TransactionEntity(type = TxnType.EXPENSE, amountMinor = Money(200), accountId = bankId2, timestamp = 200L, createdAt = 0L, updatedAt = 0L))
        txnRepo.observeByAccount(bankId1).test {
            val list = awaitItem()
            assertThat(list).hasSize(1)
            assertThat(list[0].accountId).isEqualTo(bankId1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun observeBetweenFiltersCorrectly() = runTest {
        txnRepo.save(TransactionEntity(type = TxnType.EXPENSE, amountMinor = Money(100), accountId = bankId1, timestamp = 500L, createdAt = 0L, updatedAt = 0L))
        txnRepo.save(TransactionEntity(type = TxnType.EXPENSE, amountMinor = Money(200), accountId = bankId1, timestamp = 2000L, createdAt = 0L, updatedAt = 0L))
        txnRepo.observeBetween(0L, 1000L).test {
            val list = awaitItem()
            assertThat(list).hasSize(1)
            assertThat(list[0].amountMinor).isEqualTo(Money(100))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun deleteRemovesTransaction() = runTest {
        val result = txnRepo.save(TransactionEntity(type = TxnType.EXPENSE, amountMinor = Money(100), accountId = bankId1, timestamp = 100L, createdAt = 0L, updatedAt = 0L))
        val id = (result as SaveResult.Ok).id
        val saved = db.transactionDao().byId(id)!!
        txnRepo.delete(saved)
        txnRepo.observeAll().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
