package com.notjedi.tally.core.domain

import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import org.junit.Test

class TransactionValidatorTest {
    private val bank = AccountEntity(id = 1, name = "HDFC", type = AccountType.BANK, openingBalanceMinor = Money.ZERO)
    private val bank2 = AccountEntity(id = 2, name = "Axis", type = AccountType.BANK, openingBalanceMinor = Money.ZERO)
    private val card = CardEntity(id = 5, accountId = 1, last4 = "1234", network = CardNetwork.VISA)

    private fun expense(amount: Long = 100, categoryId: Long? = 9, cardId: Long? = null, to: Long? = null) =
        TransactionEntity(
            type = TxnType.EXPENSE,
            amountMinor = Money(amount),
            accountId = 1,
            toAccountId = to,
            cardId = cardId,
            categoryId = categoryId,
            timestamp = 0,
            createdAt = 0,
            updatedAt = 0,
        )

    @Test fun validExpenseHasNoErrors() {
        assertThat(TransactionValidator.validate(expense(), bank, null)).isEmpty()
    }

    @Test fun amountMustBePositive() {
        assertThat(TransactionValidator.validate(expense(amount = 0), bank, null))
            .contains(ValidationError.NonPositiveAmount)
    }

    @Test fun expenseMustNotHaveToAccount() {
        assertThat(TransactionValidator.validate(expense(to = 2), bank, null))
            .contains(ValidationError.UnexpectedToAccount)
    }

    @Test fun transferNeedsDistinctToAccountAndNoCategory() {
        val xferSame = TransactionEntity(
            type = TxnType.TRANSFER,
            amountMinor = Money(100),
            accountId = 1,
            toAccountId = 1,
            categoryId = null,
            timestamp = 0,
            createdAt = 0,
            updatedAt = 0,
        )
        assertThat(TransactionValidator.validate(xferSame, bank, null)).contains(ValidationError.TransferToSameAccount)

        val xferWithCat = xferSame.copy(toAccountId = 2, categoryId = 9)
        assertThat(TransactionValidator.validate(xferWithCat, bank, null)).contains(ValidationError.TransferHasCategory)
    }

    @Test fun cardMustBelongToTransactionAccount() {
        val mismatch = expense(cardId = 5).copy(accountId = 2) // card 5 belongs to account 1, txn on 2
        val errs = TransactionValidator.validate(mismatch, bank2, card)
        assertThat(errs).contains(ValidationError.CardAccountMismatch)
    }
}
