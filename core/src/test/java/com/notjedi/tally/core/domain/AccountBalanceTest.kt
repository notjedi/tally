package com.notjedi.tally.core.domain

import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.TransactionEntity
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnType
import org.junit.Test

class AccountBalanceTest {

    private val now = System.currentTimeMillis()

    private val account = AccountEntity(
        id = 1L,
        name = "Checking",
        type = AccountType.BANK,
        openingBalanceMinor = Money(1_000_00L), // ₹1000
    )

    private fun txn(
        id: Long,
        type: TxnType,
        amount: Long,
        accountId: Long = 1L,
        toAccountId: Long? = null,
    ) = TransactionEntity(
        id = id,
        type = type,
        amountMinor = Money(amount),
        accountId = accountId,
        toAccountId = toAccountId,
        timestamp = now,
        createdAt = now,
        updatedAt = now,
    )

    @Test
    fun `opening balance with no transactions`() {
        assertThat(accountBalance(account, emptyList()).minor).isEqualTo(1_000_00L)
    }

    @Test
    fun `income increases balance`() {
        val txns = listOf(txn(1, TxnType.INCOME, 500_00L))
        assertThat(accountBalance(account, txns).minor).isEqualTo(1_500_00L)
    }

    @Test
    fun `expense decreases balance`() {
        val txns = listOf(txn(1, TxnType.EXPENSE, 200_00L))
        assertThat(accountBalance(account, txns).minor).isEqualTo(800_00L)
    }

    @Test
    fun `transfer out decreases balance`() {
        val txns = listOf(txn(1, TxnType.TRANSFER, 300_00L, accountId = 1L, toAccountId = 2L))
        assertThat(accountBalance(account, txns).minor).isEqualTo(700_00L)
    }

    @Test
    fun `transfer in increases balance`() {
        val txns = listOf(txn(1, TxnType.TRANSFER, 400_00L, accountId = 2L, toAccountId = 1L))
        assertThat(accountBalance(account, txns).minor).isEqualTo(1_400_00L)
    }

    @Test
    fun `unrelated transactions do not affect balance`() {
        val txns = listOf(
            txn(1, TxnType.EXPENSE, 100_00L, accountId = 99L),
            txn(2, TxnType.INCOME, 200_00L, accountId = 99L),
        )
        assertThat(accountBalance(account, txns).minor).isEqualTo(1_000_00L)
    }

    @Test
    fun `combined income expense and transfers`() {
        // opening=1000, +income 500, -expense 200, -transfer out 100, +transfer in 50 => 1250
        val txns = listOf(
            txn(1, TxnType.INCOME, 500_00L),
            txn(2, TxnType.EXPENSE, 200_00L),
            txn(3, TxnType.TRANSFER, 100_00L, accountId = 1L, toAccountId = 2L),
            txn(4, TxnType.TRANSFER, 50_00L, accountId = 2L, toAccountId = 1L),
        )
        assertThat(accountBalance(account, txns).minor).isEqualTo(1_250_00L)
    }
}
