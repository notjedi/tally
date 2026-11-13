package com.notjedi.tally.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import com.notjedi.tally.core.database.entity.AccountEntity
import com.notjedi.tally.core.database.entity.AccountWithBalanceRow
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.SplitEntity
import com.notjedi.tally.core.database.entity.SplitShareEntity
import com.notjedi.tally.core.database.entity.CategoryEntity
import com.notjedi.tally.core.database.entity.CounterpartyAliasEntity
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.database.entity.CounterpartyTotalsRow
import com.notjedi.tally.core.database.entity.CounterpartyWithAliasesRow
import com.notjedi.tally.core.database.entity.DayTotalRow
import com.notjedi.tally.core.database.entity.IdAmount
import com.notjedi.tally.core.database.entity.SettingsEntity
import com.notjedi.tally.core.database.entity.TxnEntity
import com.notjedi.tally.core.database.entity.TxnRow
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun observe(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): SettingsEntity?

    @Upsert
    suspend fun upsert(settings: SettingsEntity)
}

@Dao
interface AccountDao {
    @Query(
        """
        SELECT a.*, b.balance_minor FROM account a
        JOIN account_balance b ON b.account_id = a.id
        WHERE (:includeArchived OR a.archived_at IS NULL)
        ORDER BY a.sort_order, a.name COLLATE NOCASE
        """,
    )
    fun observeWithBalances(includeArchived: Boolean): Flow<List<AccountWithBalanceRow>>

    @Query("SELECT * FROM account WHERE id = :id")
    suspend fun byId(id: String): AccountEntity?

    @Query("SELECT * FROM account")
    suspend fun all(): List<AccountEntity>

    @Query("SELECT COUNT(*) FROM account")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(account: AccountEntity)

    @Query("UPDATE account SET archived_at = :at, updated_at = :now WHERE id = :id")
    suspend fun setArchived(id: String, at: Long?, now: Long)

    @Query("UPDATE account SET sort_order = :order, updated_at = :now WHERE id = :id")
    suspend fun setSortOrder(id: String, order: Int, now: Long)

    @Query("UPDATE account SET currency = :currency, opening_balance_minor = :openingMinor, updated_at = :now WHERE id = :id")
    suspend fun relabel(id: String, currency: String, openingMinor: Long, now: Long)
}

@Dao
interface CategoryDao {
    @Query(
        """
        SELECT * FROM category
        WHERE kind = :kind AND (:includeArchived OR archived_at IS NULL)
        ORDER BY sort_order, name COLLATE NOCASE
        """,
    )
    fun observe(kind: String, includeArchived: Boolean): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun byId(id: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Upsert
    suspend fun upsert(category: CategoryEntity)

    @Query("UPDATE category SET archived_at = :at, updated_at = :now WHERE id = :id")
    suspend fun setArchived(id: String, at: Long?, now: Long)

    @Query("UPDATE category SET sort_order = :order, updated_at = :now WHERE id = :id")
    suspend fun setSortOrder(id: String, order: Int, now: Long)

    @Query("SELECT COUNT(*) FROM category WHERE parent_id = :id")
    suspend fun childCount(id: String): Int

    @Query("SELECT COUNT(*) FROM txn WHERE category_id = :id")
    suspend fun txnCount(id: String): Int

    @Query("UPDATE txn SET category_id = :to, updated_at = :now WHERE category_id = :from")
    suspend fun moveTransactions(from: String, to: String, now: Long)

    @Query("UPDATE counterparty SET default_category_id = :to, updated_at = :now WHERE default_category_id = :from")
    suspend fun moveMerchantDefaults(from: String, to: String, now: Long)

    @Query("UPDATE category SET parent_id = :to, updated_at = :now WHERE parent_id = :from")
    suspend fun moveChildren(from: String, to: String, now: Long)

    @Query("DELETE FROM category WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CounterpartyDao {
    /** Recently used first, then alphabetical. Excludes "Me". */
    @Query(
        """
        SELECT cp.* FROM counterparty cp
        LEFT JOIN (SELECT counterparty_id, MAX(occurred_at) AS last_used FROM txn GROUP BY counterparty_id) u
               ON u.counterparty_id = cp.id
        WHERE cp.archived_at IS NULL AND cp.is_self = 0 AND (:kind IS NULL OR cp.kind = :kind)
        ORDER BY u.last_used IS NULL, u.last_used DESC, cp.name COLLATE NOCASE
        LIMIT :limit
        """,
    )
    fun observeRecent(kind: String?, limit: Int): Flow<List<CounterpartyEntity>>

    /** Name prefix (FTS) or alias substring (UPI ID, phone…). */
    @Query(
        """
        SELECT cp.* FROM counterparty cp
        LEFT JOIN (SELECT counterparty_id, MAX(occurred_at) AS last_used FROM txn GROUP BY counterparty_id) u
               ON u.counterparty_id = cp.id
        WHERE cp.archived_at IS NULL AND cp.is_self = 0 AND (:kind IS NULL OR cp.kind = :kind)
          AND (cp.rowid IN (SELECT rowid FROM counterparty_fts WHERE counterparty_fts MATCH :match)
               OR cp.id IN (SELECT counterparty_id FROM counterparty_alias WHERE value LIKE :aliasLike))
        ORDER BY u.last_used IS NULL, u.last_used DESC, cp.name COLLATE NOCASE
        LIMIT :limit
        """,
    )
    fun observeSearch(match: String, aliasLike: String, kind: String?, limit: Int): Flow<List<CounterpartyEntity>>

    @Query("SELECT * FROM counterparty WHERE kind = :kind AND (:includeArchived OR archived_at IS NULL) AND is_self = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(kind: String, includeArchived: Boolean): Flow<List<CounterpartyEntity>>

    @Query("SELECT * FROM counterparty WHERE id = :id")
    suspend fun byId(id: String): CounterpartyEntity?

    @Transaction
    @Query("SELECT * FROM counterparty WHERE id = :id")
    fun observeWithAliases(id: String): Flow<CounterpartyWithAliasesRow?>

    @Query("SELECT * FROM counterparty WHERE contact_lookup_key = :lookupKey")
    suspend fun byContactLookupKey(lookupKey: String): CounterpartyEntity?

    @Query("SELECT * FROM counterparty WHERE contact_lookup_key IS NOT NULL")
    suspend fun linkedToContacts(): List<CounterpartyEntity>

    @Query("SELECT * FROM counterparty WHERE is_self = 1 LIMIT 1")
    suspend fun self(): CounterpartyEntity?

    @Query("SELECT * FROM counterparty WHERE kind = 'MERCHANT'")
    suspend fun allMerchants(): List<CounterpartyEntity>

    @Query("SELECT * FROM counterparty WHERE logo_key = :key LIMIT 1")
    suspend fun byLogoKey(key: String): CounterpartyEntity?

    @Query("UPDATE counterparty SET logo_key = :key, updated_at = :now WHERE id = :id")
    suspend fun setLogoKey(id: String, key: String?, now: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM category WHERE id = :id)")
    suspend fun categoryExists(id: String): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(counterparty: CounterpartyEntity)

    @Update
    suspend fun update(counterparty: CounterpartyEntity)

    @Query("DELETE FROM counterparty WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE counterparty SET archived_at = :at, updated_at = :now WHERE id = :id")
    suspend fun setArchived(id: String, at: Long?, now: Long)

    // ---- Aliases ----

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAlias(alias: CounterpartyAliasEntity)

    @Query("DELETE FROM counterparty_alias WHERE id = :id")
    suspend fun deleteAlias(id: String)

    @Query("SELECT * FROM counterparty_alias WHERE kind = :kind AND value = :value")
    suspend fun aliasByValue(kind: String, value: String): CounterpartyAliasEntity?

    @Query("SELECT * FROM counterparty_alias WHERE counterparty_id = :counterpartyId")
    suspend fun aliasesOf(counterpartyId: String): List<CounterpartyAliasEntity>

    @Query("UPDATE counterparty_alias SET counterparty_id = :to WHERE id = :aliasId")
    suspend fun moveAlias(aliasId: String, to: String)

    /** (kind, value) is globally unique, so two counterparties never share an alias: a plain move is safe. */
    @Query("UPDATE counterparty_alias SET counterparty_id = :to WHERE counterparty_id = :from")
    suspend fun moveAllAliases(from: String, to: String)
}

@Dao
interface TxnDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(rows: List<TxnEntity>)

    @Update
    suspend fun update(rows: List<TxnEntity>)

    @Delete
    suspend fun delete(rows: List<TxnEntity>)

    @Query("SELECT * FROM txn WHERE id = :id")
    suspend fun byId(id: String): TxnEntity?

    @Query("SELECT * FROM txn WHERE transfer_id = :transferId")
    suspend fun byTransferId(transferId: String): List<TxnEntity>

    @Query(TxnSql.SELECT_ROW + " WHERE t.id = :id")
    fun observeRow(id: String): Flow<TxnRow?>

    @Query(TxnSql.SELECT_ROW + " WHERE " + TxnSql.HIDE_IN_LEG_OF_PAIR + " " + TxnSql.ORDER + " LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TxnRow>>

    @RawQuery(observedEntities = [TxnEntity::class, AccountEntity::class, CategoryEntity::class, CounterpartyEntity::class, SplitEntity::class, SplitShareEntity::class, AllocationEntity::class])
    fun pagingSource(query: SupportSQLiteQuery): PagingSource<Int, TxnRow>

    @RawQuery(observedEntities = [TxnEntity::class, AccountEntity::class, CategoryEntity::class, CounterpartyEntity::class, SplitEntity::class, SplitShareEntity::class, AllocationEntity::class])
    suspend fun rows(query: SupportSQLiteQuery): List<TxnRow>

    @RawQuery(observedEntities = [TxnEntity::class, AccountEntity::class, CategoryEntity::class, CounterpartyEntity::class, SplitEntity::class, SplitShareEntity::class, AllocationEntity::class])
    fun observeRows(query: SupportSQLiteQuery): Flow<List<TxnRow>>

    /** Your-share spend, income and amount fronted for friends, per day. Transfers, settlements and excluded rows never count. */
    @Query(
        """
        SELECT local_date,
               SUM(CASE WHEN type = 'EXPENSE' THEN effective_minor ELSE 0 END) AS spent,
               SUM(CASE WHEN type = 'INCOME' THEN effective_minor ELSE 0 END) AS income,
               SUM(CASE WHEN type = 'EXPENSE' THEN fronted_minor ELSE 0 END) AS fronted
        FROM txn_effective
        WHERE local_date BETWEEN :from AND :to
          AND type IN ('EXPENSE', 'INCOME') AND exclude_from_reports = 0
        GROUP BY local_date
        """,
    )
    fun observeDayTotals(from: String, to: String): Flow<List<DayTotalRow>>

    @Query("SELECT COUNT(*) FROM txn")
    suspend fun count(): Int

    @Query("SELECT id, amount_minor FROM txn")
    suspend fun allAmounts(): List<IdAmount>

    @Query("UPDATE txn SET amount_minor = :amountMinor WHERE id = :id")
    suspend fun setAmount(id: String, amountMinor: Long)

    @Query("UPDATE txn SET counterparty_id = :to, updated_at = :now WHERE counterparty_id = :from")
    suspend fun reassignCounterparty(from: String, to: String, now: Long)

    @Query("SELECT COUNT(*) FROM txn WHERE counterparty_id = :counterpartyId")
    suspend fun countForCounterparty(counterpartyId: String): Int

    /** Paid to / received from one counterparty, optionally within a date range. */
    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount_minor END), 0) AS spent,
               COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount_minor END), 0) AS income,
               COUNT(*) AS count
        FROM txn
        WHERE counterparty_id = :counterpartyId
          AND (:from IS NULL OR local_date >= :from) AND (:to IS NULL OR local_date <= :to)
        """,
    )
    fun observeCounterpartyTotals(counterpartyId: String, from: String?, to: String?): Flow<CounterpartyTotalsRow>

    @Query("SELECT COUNT(*) FROM txn WHERE account_id = :accountId")
    suspend fun countForAccount(accountId: String): Int

    @Query("SELECT COUNT(*) FROM txn WHERE category_id = :categoryId")
    suspend fun countForCategory(categoryId: String): Int
}
