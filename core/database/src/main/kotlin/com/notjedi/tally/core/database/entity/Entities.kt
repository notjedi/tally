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
    /** Review state for money with a person (Phase 3): null = not reviewed, see [AttributionState]. */
    val attribution: String? = null,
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
    @ColumnInfo(name = "category_parent_name") val categoryParentName: String? = null,
    @ColumnInfo(name = "account_name") val accountName: String?,
    @ColumnInfo(name = "account_currency") val accountCurrency: String?,
    @ColumnInfo(name = "cp_name") val counterpartyName: String?,
    @ColumnInfo(name = "cp_kind") val counterpartyKind: String?,
    @ColumnInfo(name = "cp_tone") val counterpartyTone: String?,
    @ColumnInfo(name = "cp_photo_path") val counterpartyPhotoPath: String?,
    @ColumnInfo(name = "cp_logo_key") val counterpartyLogoKey: String? = null,
    @ColumnInfo(name = "other_account_id") val otherAccountId: String?,
    @ColumnInfo(name = "other_account_name") val otherAccountName: String?,
    @ColumnInfo(name = "split_id") val splitId: String? = null,
    @ColumnInfo(name = "split_paid_by") val splitPaidBy: String? = null,
    @ColumnInfo(name = "split_count") val splitCount: Int = 0,
    @ColumnInfo(name = "my_share_minor") val myShareMinor: Long? = null,
    /** Sum of open debts on this split involving you: + owed to you, − you owe. */
    @ColumnInfo(name = "split_open_minor") val splitOpenMinor: Long? = null,
)

data class DayTotalRow(
    @ColumnInfo(name = "local_date") val localDate: String,
    val spent: Long,
    val income: Long,
    val fronted: Long = 0,
)

data class CounterpartyWithAliasesRow(
    @Embedded val counterparty: CounterpartyEntity,
    @Relation(parentColumn = "id", entityColumn = "counterparty_id")
    val aliases: List<CounterpartyAliasEntity>,
)

data class IdAmount(val id: String, @ColumnInfo(name = "amount_minor") val amountMinor: Long)

data class CounterpartyTotalsRow(val spent: Long, val income: Long, val count: Int)

// ================================================================ Schema v2: splits

@Entity(tableName = "split_group", indices = [Index("archived_at")])
data class SplitGroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val tone: String,
    @ColumnInfo(name = "default_method") val defaultMethod: String,
    @ColumnInfo(name = "archived_at") val archivedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "group_member",
    primaryKeys = ["group_id", "counterparty_id"],
    foreignKeys = [
        ForeignKey(SplitGroupEntity::class, ["id"], ["group_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CounterpartyEntity::class, ["id"], ["counterparty_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("counterparty_id")],
)
data class GroupMemberEntity(
    @ColumnInfo(name = "group_id") val groupId: String,
    @ColumnInfo(name = "counterparty_id") val counterpartyId: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
)

/** Marks a transaction as split. At most one per transaction; goes away with it. */
@Entity(
    tableName = "split",
    foreignKeys = [
        ForeignKey(TxnEntity::class, ["id"], ["txn_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CounterpartyEntity::class, ["id"], ["paid_by_counterparty_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(SplitGroupEntity::class, ["id"], ["group_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("txn_id", unique = true), Index("group_id"), Index("paid_by_counterparty_id")],
)
data class SplitEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "txn_id") val txnId: String,
    val method: String,
    @ColumnInfo(name = "paid_by_counterparty_id") val paidBy: String,
    @ColumnInfo(name = "group_id") val groupId: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "split_share",
    foreignKeys = [
        ForeignKey(SplitEntity::class, ["id"], ["split_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(CounterpartyEntity::class, ["id"], ["counterparty_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("split_id", "counterparty_id", unique = true), Index("counterparty_id")],
)
data class SplitShareEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "split_id") val splitId: String,
    @ColumnInfo(name = "counterparty_id") val counterpartyId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "raw_value") val rawValue: String?,
)

/** Money (or a write-off) that settles part of a share. [txnId] null = settled outside Tally. */
@Entity(
    tableName = "allocation",
    foreignKeys = [
        ForeignKey(SplitShareEntity::class, ["id"], ["split_share_id"], onDelete = ForeignKey.CASCADE),
        // Deleting a payment un-settles what it paid (Undo re-inserts the allocations).
        ForeignKey(TxnEntity::class, ["id"], ["txn_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("split_share_id"), Index("txn_id")],
)
data class AllocationEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "split_share_id") val shareId: String,
    @ColumnInfo(name = "txn_id") val txnId: String?,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    val kind: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

/**
 * What each transaction costs you: your share if it's split, else the full amount,
 * minus whatever part of it settles splits (Phase 3 attribution) — that part isn't income or spend.
 * [frontedMinor] = what you paid for others on splits you paid.
 */
@DatabaseView(
    viewName = "txn_effective",
    value = """
        SELECT t.id AS id, t.local_date AS local_date, t.type AS type, t.category_id AS category_id,
               t.exclude_from_reports AS exclude_from_reports, t.amount_minor AS gross_minor,
               MAX(0, CASE WHEN s.id IS NULL THEN t.amount_minor ELSE COALESCE(me.amount_minor, 0) END
                      - COALESCE((SELECT SUM(al.amount_minor) FROM allocation al WHERE al.txn_id = t.id), 0)) AS effective_minor,
               CASE WHEN s.id IS NOT NULL AND s.paid_by_counterparty_id = st.self_counterparty_id
                    THEN t.amount_minor - COALESCE(me.amount_minor, 0) ELSE 0 END AS fronted_minor
        FROM txn t
        LEFT JOIN split s ON s.txn_id = t.id
        LEFT JOIN settings st ON st.id = 1
        LEFT JOIN split_share me ON me.split_id = s.id AND me.counterparty_id = st.self_counterparty_id
    """,
)
data class TxnEffectiveView(
    val id: String,
    @ColumnInfo(name = "local_date") val localDate: String,
    val type: String,
    @ColumnInfo(name = "category_id") val categoryId: String?,
    @ColumnInfo(name = "exclude_from_reports") val excludeFromReports: Boolean,
    @ColumnInfo(name = "gross_minor") val grossMinor: Long,
    @ColumnInfo(name = "effective_minor") val effectiveMinor: Long,
    @ColumnInfo(name = "fronted_minor") val frontedMinor: Long,
)

/** Each share minus what's been settled against it. */
@DatabaseView(
    viewName = "share_outstanding",
    value = """
        SELECT sh.id AS share_id, sh.split_id AS split_id, sh.counterparty_id AS counterparty_id,
               s.paid_by_counterparty_id AS paid_by, s.group_id AS group_id, s.txn_id AS txn_id,
               sh.amount_minor AS amount_minor,
               sh.amount_minor - COALESCE((SELECT SUM(a.amount_minor) FROM allocation a WHERE a.split_share_id = sh.id), 0)
                   AS outstanding_minor
        FROM split_share sh JOIN split s ON s.id = sh.split_id
    """,
)
data class ShareOutstandingView(
    @ColumnInfo(name = "share_id") val shareId: String,
    @ColumnInfo(name = "split_id") val splitId: String,
    @ColumnInfo(name = "counterparty_id") val counterpartyId: String,
    @ColumnInfo(name = "paid_by") val paidBy: String,
    @ColumnInfo(name = "group_id") val groupId: String?,
    @ColumnInfo(name = "txn_id") val txnId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "outstanding_minor") val outstandingMinor: Long,
)

/**
 * Only debts that involve you, one row per open share:
 * +amount when they owe you (you paid), −amount when you owe them (they paid).
 */
@DatabaseView(
    viewName = "my_debt",
    value = """
        SELECT o.share_id AS share_id, o.split_id AS split_id, o.txn_id AS txn_id, o.group_id AS group_id,
               o.counterparty_id AS person_id, o.outstanding_minor AS amount_minor
        FROM share_outstanding o JOIN settings st ON st.id = 1
        WHERE o.paid_by = st.self_counterparty_id AND o.counterparty_id <> st.self_counterparty_id
        UNION ALL
        SELECT o.share_id, o.split_id, o.txn_id, o.group_id,
               o.paid_by AS person_id, -o.outstanding_minor AS amount_minor
        FROM share_outstanding o JOIN settings st ON st.id = 1
        WHERE o.paid_by <> st.self_counterparty_id AND o.counterparty_id = st.self_counterparty_id
    """,
)
data class MyDebtView(
    @ColumnInfo(name = "share_id") val shareId: String,
    @ColumnInfo(name = "split_id") val splitId: String,
    @ColumnInfo(name = "txn_id") val txnId: String,
    @ColumnInfo(name = "group_id") val groupId: String?,
    @ColumnInfo(name = "person_id") val personId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
)

data class PersonBalanceRow(
    @ColumnInfo(name = "person_id") val personId: String,
    @ColumnInfo(name = "balance_minor") val balanceMinor: Long,
    @ColumnInfo(name = "open_count") val openCount: Int,
)

data class ShareStatusRow(
    @ColumnInfo(name = "share_id") val shareId: String,
    @ColumnInfo(name = "counterparty_id") val counterpartyId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "raw_value") val rawValue: String?,
    @ColumnInfo(name = "settled_minor") val settledMinor: Long,
    @ColumnInfo(name = "last_payment") val lastPayment: String?,
)

data class OpenShareRow(
    @ColumnInfo(name = "share_id") val shareId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
)

data class GroupWithMembers(
    @Embedded val group: SplitGroupEntity,
    @Relation(parentColumn = "id", entityColumn = "group_id")
    val members: List<GroupMemberEntity>,
)

// ================================================================ Schema v3: attribution

/** An open (or settled) share with what a list row needs. [thisMinor] = what the txn being attributed already put on it. */
data class ShareLineRow(
    @ColumnInfo(name = "share_id") val shareId: String,
    @ColumnInfo(name = "split_id") val splitId: String,
    @ColumnInfo(name = "txn_id") val txnId: String,
    val note: String?,
    @ColumnInfo(name = "cp_name") val counterpartyName: String?,
    @ColumnInfo(name = "category_name") val categoryName: String?,
    @ColumnInfo(name = "category_icon") val categoryIcon: String?,
    @ColumnInfo(name = "category_tone") val categoryTone: String?,
    @ColumnInfo(name = "group_name") val groupName: String?,
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    /** Still owed, not counting [thisMinor]. */
    @ColumnInfo(name = "left_minor") val leftMinor: Long,
    @ColumnInfo(name = "this_minor") val thisMinor: Long,
)

/** Money with a person that may pay back splits. */
data class CandidateRow(
    val id: String,
    val type: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "counterparty_id") val counterpartyId: String,
    @ColumnInfo(name = "local_date") val localDate: String,
    @ColumnInfo(name = "occurred_at") val occurredAt: Long,
    @ColumnInfo(name = "account_name") val accountName: String?,
    val attribution: String?,
    @ColumnInfo(name = "allocated_minor") val allocatedMinor: Long,
    /** Net with the person: + they owe you. */
    @ColumnInfo(name = "balance_minor") val balanceMinor: Long,
)

/** One allocation paid by a transaction, with the split it settled. */
data class PaidShareRow(
    @ColumnInfo(name = "share_id") val shareId: String,
    @ColumnInfo(name = "amount_minor") val amountMinor: Long,
    @ColumnInfo(name = "split_txn_id") val splitTxnId: String,
    val note: String?,
    @ColumnInfo(name = "cp_name") val counterpartyName: String?,
    @ColumnInfo(name = "category_name") val categoryName: String?,
    @ColumnInfo(name = "category_icon") val categoryIcon: String?,
    @ColumnInfo(name = "category_tone") val categoryTone: String?,
    @ColumnInfo(name = "local_date") val localDate: String,
)
