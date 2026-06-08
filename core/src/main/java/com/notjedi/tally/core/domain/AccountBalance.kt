package com.notjedi.tally.core.domain

import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType

/**
 * Computes the live running balance of a single account:
 *   openingBalance
 *   + Σ INCOME transactions whose accountId == account.id
 *   – Σ EXPENSE transactions whose accountId == account.id
 *   – Σ TRANSFER transactions whose accountId == account.id   (money leaves)
 *   + Σ TRANSFER transactions whose toAccountId == account.id (money arrives)
 *
 * This is a pure function with no coroutines; callers pass the full transaction list.
 */
fun accountBalance(account: AccountEntity, txns: List<TransactionEntity>): Money {
    var balance = account.openingBalanceMinor
    for (txn in txns) {
        when (txn.type) {
            TxnType.INCOME -> if (txn.accountId == account.id) balance += txn.amountMinor
            TxnType.EXPENSE -> if (txn.accountId == account.id) balance -= txn.amountMinor
            TxnType.TRANSFER -> {
                if (txn.accountId == account.id) balance -= txn.amountMinor   // outflow
                if (txn.toAccountId == account.id) balance += txn.amountMinor // inflow
            }
        }
    }
    return balance
}
