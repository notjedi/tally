package com.notjedi.tally.core.model.ledger

import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@JvmInline value class AccountId(val value: String) { companion object { fun new() = AccountId(UUID.randomUUID().toString()) } }

@JvmInline value class CategoryId(val value: String) { companion object { fun new() = CategoryId(UUID.randomUUID().toString()) } }

@JvmInline value class TxnId(val value: String) { companion object { fun new() = TxnId(UUID.randomUUID().toString()) } }

@JvmInline value class TransferId(val value: String) { companion object { fun new() = TransferId(UUID.randomUUID().toString()) } }

/** Colour family for tiles and avatars. Mirrors the design-system `Tone` without depending on it. */
enum class ToneKey { Sun, Sky, Tomato, Mint, Lilac, Rose, Neutral }

enum class AccountType { BANK, CARD, CASH, WALLET }

data class Account(
    val id: AccountId,
    val name: String,
    val type: AccountType,
    val currency: CurrencyUnit,
    val openingBalance: Money,
    val last4: String? = null,
    val institution: String? = null,
    val tone: ToneKey = ToneKey.Sky,
    val sortOrder: Int = 0,
    val includeInNetWorth: Boolean = true,
    val archived: Boolean = false,
)

data class AccountWithBalance(val account: Account, val balance: Money)

enum class CategoryKind { EXPENSE, INCOME }

data class Category(
    val id: CategoryId,
    val name: String,
    val kind: CategoryKind,
    /** Key into the icon set, e.g. "food". */
    val icon: String,
    val tone: ToneKey,
    val parentId: CategoryId? = null,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val archived: Boolean = false,
)

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,

    /** Paying back / being paid back for a split. Never spend or income. Uses [TransferDirection] IN/OUT. */
    SETTLEMENT,
}

/** Which way money moved. Set for [TransactionType.TRANSFER] legs and [TransactionType.SETTLEMENT] rows. */
enum class TransferDirection { OUT, IN }

enum class TransactionSource { MANUAL, SMS, NOTIFICATION, IMPORT }

/** One stored row. A transfer is two of these sharing [transferId]. */
data class Transaction(
    val id: TxnId,
    val type: TransactionType,
    val direction: TransferDirection?,
    /** Null only for an expense someone else paid (Phase 2 splits). */
    val accountId: AccountId?,
    val amount: Money,
    val transferId: TransferId?,
    val categoryId: CategoryId?,
    val counterpartyId: CounterpartyId?,
    val note: String?,
    val occurredAt: Instant,
    val localDate: LocalDate,
    val source: TransactionSource = TransactionSource.MANUAL,
    val sourceRef: String? = null,
    val excludeFromReports: Boolean = false,
)

/**
 * A row ready for lists and detail: the transaction plus the names it points at.
 * For a merged transfer pair, [otherAccountName] is the IN leg's account ("HDFC → Cash").
 */
data class TransactionItem(
    val transaction: Transaction,
    val accountName: String?,
    val otherAccountId: AccountId?,
    val otherAccountName: String?,
    val category: CategorySummary?,
    val counterparty: CounterpartySummary?,
    val split: SplitSummary? = null,
) {
    val id get() = transaction.id
    val type get() = transaction.type

    /** Row title: counterparty → category → note → account transfer label. */
    val title: String
        get() = counterparty?.name
            ?: if (type == TransactionType.TRANSFER) "${accountName.orEmpty()} → ${otherAccountName ?: "?"}" else null
                ?: category?.name
                ?: transaction.note
                ?: ""
}

/** What a list row needs to know about a split. */
data class SplitSummary(
    val people: Int,
    val myShare: Money,
    val paidByMe: Boolean,
    /** Open debt on this split involving you: positive = owed to you, negative = you owe. */
    val open: Money,
)

data class CategorySummary(val id: CategoryId, val name: String, val icon: String, val tone: ToneKey, val parentName: String? = null) {
    /** "Food › Coffee" for a sub-category, "Food" for a main one. */
    val label: String get() = parentName?.let { "$it › $name" } ?: name
}

data class CounterpartySummary(
    val id: CounterpartyId,
    val name: String,
    val kind: CounterpartyKind,
    val tone: ToneKey,
    val photoPath: String?,
    /** Catalog logo for merchants picked from the built-in list. */
    val logoKey: String? = null,
)
