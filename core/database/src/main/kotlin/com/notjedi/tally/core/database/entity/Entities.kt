package com.notjedi.tally.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.DatabaseView
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/*
 * Schema v1. Conventions (see docs/phase-1-design.md §3):
 * - TEXT UUID ids, never natural keys
 * - money as positive INTEGER minor units; direction from type/direction
 * - enums as stable TEXT codes
 * - ON DELETE RESTRICT, except aliases which cascade with their counterparty
 */

@Entity(
    tableName = "settings",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["default_account_id"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(CounterpartyEntity::class, ["id"], ["self_counterparty_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("default_account_id"), Index("self_counterparty_id")],
)
data class SettingsEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "base_currency") val baseCurrency: String,
    @ColumnInfo(name = "month_start_day") val monthStartDay: Int,
    @ColumnInfo(name = "week_start") val weekStart: String,
    @ColumnInfo(name = "default_account_id") val defaultAccountId: String?,
    @ColumnInfo(name = "self_counterparty_id") val selfCounterpartyId: String?,
    @ColumnInfo(name = "display_name") val displayName: String?,
    @ColumnInfo(name = "seeded_at") val seededAt: Long?,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "account", indices = [Index("archived_at", "sort_order")])
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val currency: String,
    @ColumnInfo(name = "opening_balance_minor") val openingBalanceMinor: Long,
    val last4: String?,
    val institution: String?,
    val tone: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "include_in_net_worth") val includeInNetWorth: Boolean,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "category",
    foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["parent_id"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("kind", "archived_at", "sort_order"), Index("parent_id")],
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val icon: String,
    val tone: String,
    @ColumnInfo(name = "parent_id") val parentId: String?,
    @ColumnInfo(name = "is_default") val isDefault: Boolean,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "counterparty",
    foreignKeys = [ForeignKey(CategoryEntity::class, ["id"], ["default_category_id"], onDelete = ForeignKey.SET_NULL)],
    indices = [
        Index("kind", "archived_at", "name"),
        Index("contact_lookup_key", unique = true),
        Index("default_category_id"),
    ],
)
data class CounterpartyEntity(
    @PrimaryKey val id: String,
    val kind: String,
    val name: String,
    @ColumnInfo(name = "name_source") val nameSource: String,
    val tone: String,
    @ColumnInfo(name = "photo_path") val photoPath: String?,
    @ColumnInfo(name = "photo_hash") val photoHash: String?,
    @ColumnInfo(name = "photo_source") val photoSource: String?,
    @ColumnInfo(name = "contact_lookup_key") val contactLookupKey: String?,
    @ColumnInfo(name = "contact_id") val contactId: Long?,
    @ColumnInfo(name = "contact_linked") val contactLinked: Boolean,
    @ColumnInfo(name = "is_self") val isSelf: Boolean,
    @ColumnInfo(name = "default_category_id") val defaultCategoryId: String?,
    @ColumnInfo(name = "logo_key") val logoKey: String?,
    @ColumnInfo(name = "is_builtin") val isBuiltin: Boolean,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "counterparty_alias",
    foreignKeys = [ForeignKey(CounterpartyEntity::class, ["id"], ["counterparty_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("kind", "value", unique = true), Index("counterparty_id")],
)
data class CounterpartyAliasEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "counterparty_id") val counterpartyId: String,
    val kind: String,
    val value: String,
    @ColumnInfo(name = "display_value") val displayValue: String,
    val source: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "txn",
    foreignKeys = [
        ForeignKey(AccountEntity::class, ["id"], ["account_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CategoryEntity::class, ["id"], ["category_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(CounterpartyEntity::class, ["id"], ["counterparty_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(value = ["local_date", "occurred_at"], orders = [Index.Order.DESC, Index.Order.DESC]),
        Index("account_id", "local_date"),
        Index("category_id", "local_date"),
        Index("counterparty_id", "local_date"),
        Index("type", "local_date"),
        Index("transfer_id"),
        Index("source", "source_ref", unique = true),
    ],
)
data class TxnEntity(
    @PrimaryKey val id: String,
    val type: String,
    val direction: String?,
    /** Null only for an expense someone else paid (Phase 2). */
    @ColumnInfo(name = "account_id") val accountId: String?,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "transfer_id") val transferId: String?,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    @ColumnInfo(name = "counterparty_id") val counterpartyId: String?,
    val note: String?,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "local_date") val localDate: String,
    val source: String,
    @ColumnInfo(name = "source_ref") val sourceRef: String?,
    @ColumnInfo(name = "exclude_from_reports") val excludeFromReports: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/** Full-text index over transaction notes. Kept in sync by Room triggers. */
@Fts4(contentEntity = TxnEntity::class)
@Entity(tableName = "txn_fts")
data class TxnFts(val note: String?)

/** Full-text index over counterparty names. */
@Fts4(contentEntity = CounterpartyEntity::class)
@Entity(tableName = "counterparty_fts")
data class CounterpartyFts(val name: String)

/** Account balance = opening balance ± every row on that account. Rows with no account never count. */
@DatabaseView(
    viewName = "account_balance",
    value = """
        SELECT a.id AS account_id,
               a.opening_balance_minor + COALESCE(SUM(
                 CASE WHEN t.type = 'INCOME' OR t.direction = 'IN' THEN t.amount_minor
                      ELSE -t.amount_minor END), 0) AS balance_minor
        FROM account a LEFT JOIN txn t ON t.account_id = a.id
        GROUP BY a.id
    """,
)
data class AccountBalanceView(
    @ColumnInfo(name = "account_id") val accountId: String,
    @ColumnInfo(name = "balance_minor") val balanceMinor: Long,
)

// ---- Projections ----

data class AccountWithBalanceRow(
    @Embedded val account: AccountEntity,
    @ColumnInfo(name = "balance_minor") val balanceMinor: Long,
)

/** A transaction joined with everything a list row needs. See [com.notjedi.tally.core.database.dao.TxnSql]. */
data class TxnRow(
    @Embedded val txn: TxnEntity,
    @ColumnInfo(name = "category_name") val categoryName: String?,
    @ColumnInfo(name = "category_icon") val categoryIcon: String?,
    @ColumnInfo(name = "category_tone") val categoryTone: String?,
    @ColumnInfo(name = "account_name") val accountName: String?,
    @ColumnInfo(name = "account_currency") val accountCurrency: String?,
    @ColumnInfo(name = "cp_name") val counterpartyName: String?,
    @ColumnInfo(name = "cp_kind") val counterpartyKind: String?,
    @ColumnInfo(name = "cp_tone") val counterpartyTone: String?,
    @ColumnInfo(name = "cp_photo_path") val counterpartyPhotoPath: String?,
    @ColumnInfo(name = "other_account_id") val otherAccountId: String?,
    @ColumnInfo(name = "other_account_name") val otherAccountName: String?,
)

data class DayTotalRow(
    @ColumnInfo(name = "local_date") val localDate: String,
    val spent: Long,
    val income: Long,
)

data class CounterpartyWithAliasesRow(
    @Embedded val counterparty: CounterpartyEntity,
    @Relation(parentColumn = "id", entityColumn = "counterparty_id")
    val aliases: List<CounterpartyAliasEntity>,
)

data class IdAmount(val id: String, @ColumnInfo(name = "amount_minor") val amountMinor: Long)

data class CounterpartyTotalsRow(val spent: Long, val income: Long, val count: Int)
