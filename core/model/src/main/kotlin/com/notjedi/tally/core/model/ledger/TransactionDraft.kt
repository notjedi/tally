package com.notjedi.tally.core.model.ledger

import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.money.Money
import java.time.Instant
import java.time.ZoneId

/**
 * What the Add/Edit screen is editing. Turns into one row (expense/income) or two (transfer).
 * For a transfer, [accountId] is the "from" account and [toAccountId] the "to" account.
 */
data class TransactionDraft(
    val type: TransactionType,
    val amount: Money?,
    val accountId: AccountId?,
    val toAccountId: AccountId? = null,
    val categoryId: CategoryId? = null,
    val counterpartyId: CounterpartyId? = null,
    val note: String? = null,
    val occurredAt: Instant,
    val zone: ZoneId,
    val excludeFromReports: Boolean = false,
    /** Set when editing: the row (or the OUT leg of a transfer). */
    val editing: TxnId? = null,
    /** A split expense someone else paid: it has no account of yours. */
    val paidByOther: Boolean = false,
)

enum class DraftError {
    AmountMissing,
    AmountNotPositive,
    AccountMissing,
    ToAccountMissing,
    SameAccount,
    CategoryMissing,
    CategoryWrongKind,
    CounterpartyOnTransfer,
}

/**
 * Checks everything that doesn't need the database. The repository adds DB checks
 * (category kind, both accounts in the same currency).
 */
fun TransactionDraft.validate(): List<DraftError> = buildList {
    when {
        amount == null -> add(DraftError.AmountMissing)
        !amount.isPositive -> add(DraftError.AmountNotPositive)
    }
    if (accountId == null && !paidByOther) add(DraftError.AccountMissing)
    if (type == TransactionType.TRANSFER) {
        if (toAccountId == null) add(DraftError.ToAccountMissing)
        else if (toAccountId == accountId) add(DraftError.SameAccount)
        if (counterpartyId != null) add(DraftError.CounterpartyOnTransfer)
    } else if (categoryId == null) {
        add(DraftError.CategoryMissing)
    }
}

fun TransactionType.categoryKind(): CategoryKind? = when (this) {
    TransactionType.EXPENSE -> CategoryKind.EXPENSE
    TransactionType.INCOME -> CategoryKind.INCOME
    TransactionType.TRANSFER, TransactionType.SETTLEMENT -> null
}
