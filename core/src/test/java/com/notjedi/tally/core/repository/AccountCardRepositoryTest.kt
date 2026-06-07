package com.notjedi.tally.core.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.TallyDatabase
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.Money
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AccountCardRepositoryTest {
    private lateinit var db: TallyDatabase
    private lateinit var accountRepo: AccountRepository
    private lateinit var cardRepo: CardRepository

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TallyDatabase::class.java,
        ).allowMainThreadQueries().build()
        accountRepo = AccountRepositoryImpl(db.accountDao())
        cardRepo = CardRepositoryImpl(db.cardDao())
    }

    @After fun tearDown() = db.close()

    @Test fun upsertAndObserveAccount() = runTest {
        val id = accountRepo.upsert(AccountEntity(name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
        accountRepo.observeAll().test {
            val list = awaitItem()
            assertThat(list).hasSize(1)
            assertThat(list[0].id).isEqualTo(id)
            assertThat(list[0].name).isEqualTo("HDFC")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun observeAccountById() = runTest {
        val id = accountRepo.upsert(AccountEntity(name = "SBI", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
        accountRepo.observe(id).test {
            val account = awaitItem()
            assertThat(account).isNotNull()
            assertThat(account!!.name).isEqualTo("SBI")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setArchivedHidesFromObserveAll() = runTest {
        val id = accountRepo.upsert(AccountEntity(name = "OldBank", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
        accountRepo.setArchived(id, true)
        accountRepo.observeAll().test {
            val list = awaitItem()
            assertThat(list).isEmpty() // archived accounts not in observeAll
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun cardAddRejectsNonBankAccount() = runTest {
        val cashAccId = accountRepo.upsert(AccountEntity(name = "Cash", type = AccountType.CASH, openingBalanceMinor = Money.ZERO))
        val cashAcc = AccountEntity(id = cashAccId, name = "Cash", type = AccountType.CASH, openingBalanceMinor = Money.ZERO)
        val card = CardEntity(accountId = cashAccId, last4 = "1234", network = CardNetwork.VISA)
        val result = cardRepo.add(card, cashAcc)
        assertThat(result).isInstanceOf(SaveResult.Invalid::class.java)
        assertThat((result as SaveResult.Invalid).errors).contains(ValidationError.CardRequiresBankAccount)
    }

    @Test fun cardAddAcceptsBankAccount() = runTest {
        val bankId = accountRepo.upsert(AccountEntity(name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
        val bankAcc = AccountEntity(id = bankId, name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO)
        val card = CardEntity(accountId = bankId, last4 = "5678", network = CardNetwork.MASTERCARD)
        val result = cardRepo.add(card, bankAcc)
        assertThat(result).isInstanceOf(SaveResult.Ok::class.java)
        val id = (result as SaveResult.Ok).id
        assertThat(id).isGreaterThan(0L)
    }

    @Test fun observeCardsByAccount() = runTest {
        val bankId = accountRepo.upsert(AccountEntity(name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO))
        val bankAcc = AccountEntity(id = bankId, name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO)
        cardRepo.add(CardEntity(accountId = bankId, last4 = "1111", network = CardNetwork.VISA), bankAcc)
        cardRepo.add(CardEntity(accountId = bankId, last4 = "2222", network = CardNetwork.RUPAY), bankAcc)
        cardRepo.observeByAccount(bankId).test {
            val cards = awaitItem()
            assertThat(cards).hasSize(2)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
