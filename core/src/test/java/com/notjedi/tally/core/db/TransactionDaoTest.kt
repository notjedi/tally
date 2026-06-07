package com.notjedi.tally.core.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.dao.AccountDao
import com.notjedi.tally.core.db.dao.TransactionDao
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.AccountType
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
class TransactionDaoTest {
    private lateinit var db: TallyDatabase
    private lateinit var accounts: AccountDao
    private lateinit var txns: TransactionDao

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TallyDatabase::class.java,
        ).allowMainThreadQueries().build()
        accounts = db.accountDao()
        txns = db.transactionDao()
    }

    @After fun tearDown() = db.close()

    @Test fun insertAndObserveByDateRange() = runTest {
        val acc = accounts.insert(
            AccountEntity(
                name = "HDFC",
                type = AccountType.BANK,
                openingBalanceMinor = Money.ZERO,
            )
        )
        txns.insert(
            TransactionEntity(
                type = TxnType.EXPENSE,
                amountMinor = Money(420),
                accountId = acc,
                timestamp = 1000,
                createdAt = 0,
                updatedAt = 0,
            )
        )
        txns.observeBetween(0, 2000).test {
            val items = awaitItem()
            assertThat(items).hasSize(1)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun insertAndRetrieveById() = runTest {
        val acc = accounts.insert(
            AccountEntity(
                name = "SBI",
                type = AccountType.BANK,
                openingBalanceMinor = Money.ZERO,
            )
        )
        val id = txns.insert(
            TransactionEntity(
                type = TxnType.INCOME,
                amountMinor = Money(5000),
                accountId = acc,
                timestamp = 2000,
                createdAt = 100,
                updatedAt = 100,
            )
        )
        val found = txns.byId(id)
        assertThat(found).isNotNull()
        assertThat(found!!.amountMinor).isEqualTo(Money(5000))
        assertThat(found.type).isEqualTo(TxnType.INCOME)
    }

    @Test fun observeAll() = runTest {
        val acc = accounts.insert(
            AccountEntity(
                name = "Cash",
                type = AccountType.CASH,
                openingBalanceMinor = Money.ZERO,
            )
        )
        txns.insert(
            TransactionEntity(
                type = TxnType.EXPENSE,
                amountMinor = Money(100),
                accountId = acc,
                timestamp = 500,
                createdAt = 0,
                updatedAt = 0,
            )
        )
        txns.insert(
            TransactionEntity(
                type = TxnType.EXPENSE,
                amountMinor = Money(200),
                accountId = acc,
                timestamp = 600,
                createdAt = 0,
                updatedAt = 0,
            )
        )
        txns.observeAll().test {
            val items = awaitItem()
            assertThat(items).hasSize(2)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun deleteTransaction() = runTest {
        val acc = accounts.insert(
            AccountEntity(
                name = "Wallet",
                type = AccountType.WALLET,
                openingBalanceMinor = Money.ZERO,
            )
        )
        val txn = TransactionEntity(
            type = TxnType.EXPENSE,
            amountMinor = Money(300),
            accountId = acc,
            timestamp = 3000,
            createdAt = 0,
            updatedAt = 0,
        )
        val id = txns.insert(txn)
        txns.delete(txn.copy(id = id))
        assertThat(txns.byId(id)).isNull()
    }
}
