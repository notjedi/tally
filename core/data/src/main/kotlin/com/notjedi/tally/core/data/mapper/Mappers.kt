package com.notjedi.tally.core.data.mapper

import com.notjedi.tally.core.database.entity.AccountEntity
import com.notjedi.tally.core.database.entity.CategoryEntity
import com.notjedi.tally.core.database.entity.CounterpartyAliasEntity
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.database.entity.SettingsEntity
import com.notjedi.tally.core.database.entity.TxnEntity
import com.notjedi.tally.core.database.entity.TxnRow
import com.notjedi.tally.core.model.counterparty.Alias
import com.notjedi.tally.core.model.counterparty.AliasId
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.ContactLink
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.FieldSource
import com.notjedi.tally.core.model.ledger.Account
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountType
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.CategoryKind
import com.notjedi.tally.core.model.ledger.CategorySummary
import com.notjedi.tally.core.model.ledger.CounterpartySummary
import com.notjedi.tally.core.model.ledger.SplitSummary
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.ledger.Transaction
import com.notjedi.tally.core.model.ledger.TransactionItem
import com.notjedi.tally.core.model.ledger.TransactionSource
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.ledger.TransferDirection
import com.notjedi.tally.core.model.ledger.TransferId
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.CurrencyUnit
import com.notjedi.tally.core.model.money.Money
import com.notjedi.tally.core.model.settings.Settings
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

/*
 * Entity ↔ model mapping. Entities never leave core:data.
 * Unknown enum codes fall back to a safe default instead of crashing (e.g. a newer backup on an older app).
 */

internal fun tone(code: String?): ToneKey = ToneKey.entries.firstOrNull { it.name == code } ?: ToneKey.Neutral

internal fun currency(code: String?, fallback: CurrencyUnit): CurrencyUnit =
    code?.let { runCatching { CurrencyUnit.of(it) }.getOrNull() } ?: fallback

internal fun AccountEntity.toModel(): Account {
    val cur = currency(currency, CurrencyUnit.INR)
    return Account(
        id = AccountId(id),
        name = name,
        type = AccountType.entries.firstOrNull { it.name == type } ?: AccountType.BANK,
        currency = cur,
        openingBalance = Money(openingBalanceMinor, cur),
        last4 = last4,
        institution = institution,
        tone = tone(tone),
        sortOrder = sortOrder,
        includeInNetWorth = includeInNetWorth,
        archived = archivedAt != null,
    )
}

internal fun Account.toEntity(createdAt: Long, now: Long, archivedAt: Long?) = AccountEntity(
    id = id.value,
    name = name.trim(),
    type = type.name,
    currency = currency.code.value,
    openingBalanceMinor = openingBalance.minor,
    last4 = last4?.takeLast(4),
    institution = institution,
    tone = tone.name,
    sortOrder = sortOrder,
    includeInNetWorth = includeInNetWorth,
    archivedAt = archivedAt,
    createdAt = createdAt,
    updatedAt = now,
)

internal fun CategoryEntity.toModel() = Category(
    id = CategoryId(id),
    name = name,
    kind = CategoryKind.entries.firstOrNull { it.name == kind } ?: CategoryKind.EXPENSE,
    icon = icon,
    tone = tone(tone),
    parentId = parentId?.let(::CategoryId),
    isDefault = isDefault,
    sortOrder = sortOrder,
    archived = archivedAt != null,
)

internal fun Category.toEntity(createdAt: Long, now: Long, archivedAt: Long?) = CategoryEntity(
    id = id.value,
    name = name.trim(),
    kind = kind.name,
    icon = icon,
    tone = tone.name,
    parentId = parentId?.value,
    isDefault = isDefault,
    sortOrder = sortOrder,
    archivedAt = archivedAt,
    createdAt = createdAt,
    updatedAt = now,
)

internal fun fieldSource(code: String?): FieldSource? = FieldSource.entries.firstOrNull { it.name == code }

internal fun CounterpartyEntity.toModel() = Counterparty(
    id = CounterpartyId(id),
    kind = CounterpartyKind.entries.firstOrNull { it.name == kind } ?: CounterpartyKind.MERCHANT,
    name = name,
    nameSource = fieldSource(nameSource) ?: FieldSource.USER,
    tone = tone(tone),
    photoPath = photoPath,
    photoHash = photoHash,
    photoSource = fieldSource(photoSource),
    contact = contactLookupKey?.let { ContactLink(it, contactId, contactLinked) },
    isSelf = isSelf,
    defaultCategoryId = defaultCategoryId?.let(::CategoryId),
    logoKey = logoKey,
    isBuiltin = isBuiltin,
    archived = archivedAt != null,
)

internal fun Counterparty.toEntity(createdAt: Long, now: Long, archivedAt: Long?) = CounterpartyEntity(
    id = id.value,
    kind = kind.name,
    name = name.trim(),
    nameSource = nameSource.name,
    tone = tone.name,
    photoPath = photoPath,
    photoHash = photoHash,
    photoSource = photoSource?.name,
    contactLookupKey = contact?.lookupKey,
    contactId = contact?.contactId,
    contactLinked = contact?.linked ?: false,
    isSelf = isSelf,
    defaultCategoryId = defaultCategoryId?.value,
    logoKey = logoKey,
    isBuiltin = isBuiltin,
    archivedAt = archivedAt,
    createdAt = createdAt,
    updatedAt = now,
)

internal fun CounterpartyAliasEntity.toModel() = Alias(
    id = AliasId(id),
    counterpartyId = CounterpartyId(counterpartyId),
    kind = AliasKind.entries.firstOrNull { it.name == kind } ?: AliasKind.SMS_NAME,
    value = value,
    displayValue = displayValue,
    source = fieldSource(source) ?: FieldSource.USER,
)

internal fun TxnEntity.toModel(cur: CurrencyUnit) = Transaction(
    id = TxnId(id),
    type = TransactionType.entries.firstOrNull { it.name == type } ?: TransactionType.EXPENSE,
    direction = direction?.let { d -> TransferDirection.entries.firstOrNull { it.name == d } },
    accountId = accountId?.let(::AccountId),
    amount = Money(amountMinor, cur),
    transferId = transferId?.let(::TransferId),
    categoryId = categoryId?.let(::CategoryId),
    counterpartyId = counterpartyId?.let(::CounterpartyId),
    note = note,
    occurredAt = Instant.ofEpochMilli(occurredAt),
    localDate = LocalDate.parse(localDate),
    source = TransactionSource.entries.firstOrNull { it.name == source } ?: TransactionSource.MANUAL,
    sourceRef = sourceRef,
    excludeFromReports = excludeFromReports,
)

internal fun Transaction.toEntity(createdAt: Long, now: Long) = TxnEntity(
    id = id.value,
    type = type.name,
    direction = direction?.name,
    accountId = accountId?.value,
    amountMinor = amount.minor,
    transferId = transferId?.value,
    categoryId = categoryId?.value,
    counterpartyId = counterpartyId?.value,
    note = note?.trim()?.ifEmpty { null },
    occurredAt = occurredAt.toEpochMilli(),
    localDate = localDate.toString(),
    source = source.name,
    sourceRef = sourceRef,
    excludeFromReports = excludeFromReports,
    createdAt = createdAt,
    updatedAt = now,
)

/** Account-less rows (someone else paid) use the base currency. */
internal fun TxnRow.toItem(base: CurrencyUnit): TransactionItem = itemIn(currency(accountCurrency, base))

private fun TxnRow.itemIn(cur: CurrencyUnit) = TransactionItem(
    split = splitId?.let {
        SplitSummary(
            people = splitCount,
            myShare = Money(myShareMinor ?: 0, cur),
            // Invariant: a split you paid has your account; someone else's has none.
            paidByMe = txn.accountId != null,
            open = Money(splitOpenMinor ?: 0, cur),
        )
    },
    transaction = txn.toModel(cur),
    accountName = accountName,
    otherAccountId = otherAccountId?.let(::AccountId),
    otherAccountName = otherAccountName,
    category = txn.categoryId?.let { id -> CategorySummary(CategoryId(id), categoryName.orEmpty(), categoryIcon.orEmpty(), tone(categoryTone), categoryParentName) },
    counterparty = txn.counterpartyId?.let { id ->
        CounterpartySummary(
            id = CounterpartyId(id),
            name = counterpartyName.orEmpty(),
            kind = CounterpartyKind.entries.firstOrNull { it.name == counterpartyKind } ?: CounterpartyKind.MERCHANT,
            tone = tone(counterpartyTone),
            photoPath = counterpartyPhotoPath,
            logoKey = counterpartyLogoKey,
        )
    },
)

internal fun SettingsEntity.toModel() = Settings(
    baseCurrency = currency(baseCurrency, CurrencyUnit.INR),
    monthStartDay = monthStartDay,
    weekStart = DayOfWeek.entries.firstOrNull { it.name == weekStart } ?: DayOfWeek.MONDAY,
    defaultAccountId = defaultAccountId?.let(::AccountId),
    selfCounterpartyId = selfCounterpartyId?.let(::CounterpartyId),
    displayName = displayName,
)
