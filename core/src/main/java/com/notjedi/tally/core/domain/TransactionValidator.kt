package com.notjedi.tally.core.domain

import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.TxnType

object TransactionValidator {
    /** [sourceAccount] = the txn's accountId row; [card] = the txn's cardId row (or null). */
    fun validate(txn: TransactionEntity, sourceAccount: AccountEntity, card: CardEntity?): List<ValidationError> =
        buildList {
            if (txn.amountMinor.minor <= 0) add(ValidationError.NonPositiveAmount)
            when (txn.type) {
                TxnType.TRANSFER -> {
                    when (txn.toAccountId) {
                        null -> add(ValidationError.TransferMissingToAccount)
                        txn.accountId -> add(ValidationError.TransferToSameAccount)
                    }
                    if (txn.categoryId != null) add(ValidationError.TransferHasCategory)
                }
                TxnType.EXPENSE, TxnType.INCOME -> {
                    if (txn.toAccountId != null) add(ValidationError.UnexpectedToAccount)
                }
            }
            if (card != null && card.accountId != txn.accountId) add(ValidationError.CardAccountMismatch)
        }
}
