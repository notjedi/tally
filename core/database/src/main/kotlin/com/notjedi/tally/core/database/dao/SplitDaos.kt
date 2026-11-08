package com.notjedi.tally.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.GroupMemberEntity
import com.notjedi.tally.core.database.entity.GroupWithMembers
import com.notjedi.tally.core.database.entity.OpenShareRow
import com.notjedi.tally.core.database.entity.PersonBalanceRow
import com.notjedi.tally.core.database.entity.ShareStatusRow
import com.notjedi.tally.core.database.entity.SplitEntity
import com.notjedi.tally.core.database.entity.SplitGroupEntity
import com.notjedi.tally.core.database.entity.SplitShareEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SplitDao {
    @Query("SELECT * FROM split WHERE txn_id = :txnId")
    suspend fun byTxn(txnId: String): SplitEntity?

    @Query("SELECT * FROM split WHERE txn_id = :txnId")
    fun observeByTxn(txnId: String): Flow<SplitEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(split: SplitEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertShares(shares: List<SplitShareEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAllocations(rows: List<AllocationEntity>)

    @Query("SELECT * FROM split_share WHERE split_id = :splitId")
    suspend fun sharesOf(splitId: String): List<SplitShareEntity>

    @Query("SELECT a.* FROM allocation a JOIN split_share sh ON sh.id = a.split_share_id WHERE sh.split_id = :splitId")
    suspend fun allocationsOf(splitId: String): List<AllocationEntity>

    @Query("SELECT * FROM allocation WHERE txn_id = :txnId")
    suspend fun allocationsByPayment(txnId: String): List<AllocationEntity>

    @Query("DELETE FROM split WHERE txn_id = :txnId")
    suspend fun deleteByTxn(txnId: String)

    @Query("UPDATE split_share SET amount_minor = :amountMinor WHERE id = :shareId")
    suspend fun setShareAmount(shareId: String, amountMinor: Long)

    @Query("UPDATE split SET updated_at = :now WHERE id = :splitId")
    suspend fun touch(splitId: String, now: Long)

    /** Each share with what's been settled and the latest payment that touched it. */
    @Query(
        """
        SELECT sh.id AS share_id, sh.counterparty_id AS counterparty_id, sh.amount_minor AS amount_minor, sh.raw_value AS raw_value,
               COALESCE((SELECT SUM(a.amount_minor) FROM allocation a WHERE a.split_share_id = sh.id), 0) AS settled_minor,
               (SELECT a.txn_id FROM allocation a WHERE a.split_share_id = sh.id AND a.txn_id IS NOT NULL
                ORDER BY a.created_at DESC LIMIT 1) AS last_payment
        FROM split_share sh WHERE sh.split_id = :splitId
        """,
    )
    fun observeShares(splitId: String): Flow<List<ShareStatusRow>>

    /** Net with every person you have a split with (positive = they owe you). */
    @Query(
        """
        SELECT person_id, SUM(amount_minor) AS balance_minor,
               SUM(CASE WHEN amount_minor <> 0 THEN 1 ELSE 0 END) AS open_count
        FROM my_debt GROUP BY person_id
        """,
    )
    fun observeBalances(): Flow<List<PersonBalanceRow>>

    @Query(
        """
        SELECT person_id, SUM(amount_minor) AS balance_minor,
               SUM(CASE WHEN amount_minor <> 0 THEN 1 ELSE 0 END) AS open_count
        FROM my_debt WHERE group_id = :groupId GROUP BY person_id
        """,
    )
    fun observeGroupBalances(groupId: String): Flow<List<PersonBalanceRow>>

    /**
     * Open shares with one person, oldest first — what Settle up pays off.
     * [theyOwe] true: their shares on splits you paid. False: your shares on splits they paid.
     */
    @Query(
        """
        SELECT d.share_id AS share_id, ABS(d.amount_minor) AS amount_minor
        FROM my_debt d JOIN txn t ON t.id = d.txn_id
        WHERE d.person_id = :personId
          AND ((:theyOwe AND d.amount_minor > 0) OR (NOT :theyOwe AND d.amount_minor < 0))
        ORDER BY t.occurred_at, t.id
        """,
    )
    suspend fun openShares(personId: String, theyOwe: Boolean): List<OpenShareRow>

    /** Your net with each group (positive = the group owes you). */
    @Query("SELECT group_id AS person_id, SUM(amount_minor) AS balance_minor, COUNT(*) AS open_count FROM my_debt WHERE group_id IS NOT NULL GROUP BY group_id")
    fun observeGroupNets(): Flow<List<PersonBalanceRow>>

    @Query("SELECT COALESCE(SUM(t.amount_minor), 0) FROM split s JOIN txn t ON t.id = s.txn_id WHERE s.group_id = :groupId")
    fun observeGroupSpend(groupId: String): Flow<Long>

    /** The group you last used with this payee, for prefilling the editor. */
    @Query(
        """
        SELECT s.group_id FROM split s JOIN txn t ON t.id = s.txn_id
        WHERE t.counterparty_id = :counterpartyId AND s.group_id IS NOT NULL
        ORDER BY t.occurred_at DESC LIMIT 1
        """,
    )
    suspend fun lastGroupFor(counterpartyId: String): String?

    /** People from your most recent split, for prefilling when there's no group. */
    @Query(
        """
        SELECT sh.counterparty_id FROM split_share sh
        WHERE sh.split_id = (SELECT s.id FROM split s JOIN txn t ON t.id = s.txn_id ORDER BY t.occurred_at DESC LIMIT 1)
        """,
    )
    suspend fun lastSplitPeople(): List<String>

    @Query("SELECT COUNT(*) FROM split")
    suspend fun count(): Int
}

@Dao
interface GroupDao {
    @Transaction
    @Query("SELECT * FROM split_group WHERE (:includeArchived OR archived_at IS NULL) ORDER BY updated_at DESC")
    fun observeAll(includeArchived: Boolean): Flow<List<GroupWithMembers>>

    @Transaction
    @Query("SELECT * FROM split_group WHERE id = :id")
    fun observe(id: String): Flow<GroupWithMembers?>

    @Transaction
    @Query("SELECT * FROM split_group WHERE id = :id")
    suspend fun get(id: String): GroupWithMembers?

    @Upsert
    suspend fun upsert(group: SplitGroupEntity)

    @Query("DELETE FROM group_member WHERE group_id = :groupId")
    suspend fun clearMembers(groupId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<GroupMemberEntity>)

    @Query("UPDATE split_group SET archived_at = :at, updated_at = :now WHERE id = :id")
    suspend fun setArchived(id: String, at: Long?, now: Long)
}
