package com.notjedi.tally.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.notjedi.tally.core.database.entity.AllocationEntity
import com.notjedi.tally.core.database.entity.CandidateRow
import com.notjedi.tally.core.database.entity.PaidShareRow
import com.notjedi.tally.core.database.entity.ShareLineRow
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

/** Phase 3: money with a person that pays back splits. */
@Dao
interface AttributionDao {
    /**
     * Shares between you and [personId]. [theyOwe] true: their shares on splits you paid; false: yours on theirs.
     * [exclude] = a payment being re-attributed: its own allocations count as [ShareLineRow.thisMinor], not as settled.
     * Oldest first.
     */
    @Query(SHARE_LINES)
    suspend fun shareLines(personId: String, theyOwe: Boolean, exclude: String): List<ShareLineRow>

    @Query(SHARE_LINES)
    fun observeShareLines(personId: String, theyOwe: Boolean, exclude: String): Flow<List<ShareLineRow>>

    /**
     * Income from someone who owes you, or a payment to someone you owe, since [from].
     * [personId] null = everyone. [includeReviewed] also returns ones you attributed or dismissed.
     */
    @Query(
        """
        SELECT * FROM (
            SELECT t.id AS id, t.type AS type, t.amount_minor AS amount_minor, t.counterparty_id AS counterparty_id,
                   t.local_date AS local_date, t.occurred_at AS occurred_at, a.name AS account_name, t.attribution AS attribution,
                   COALESCE((SELECT SUM(al.amount_minor) FROM allocation al WHERE al.txn_id = t.id), 0) AS allocated_minor,
                   COALESCE((SELECT SUM(d.amount_minor) FROM my_debt d WHERE d.person_id = t.counterparty_id), 0) AS balance_minor
            FROM txn t
            JOIN counterparty cp ON cp.id = t.counterparty_id AND cp.kind = 'PERSON' AND cp.is_self = 0
            LEFT JOIN account a ON a.id = t.account_id
            WHERE t.type IN ('INCOME', 'EXPENSE') AND t.local_date >= :from
              AND (:personId IS NULL OR t.counterparty_id = :personId)
              AND NOT EXISTS (SELECT 1 FROM split s WHERE s.txn_id = t.id)
        )
        WHERE (:includeReviewed AND allocated_minor > 0)
           OR (attribution IS NULL AND allocated_minor < amount_minor
               AND ((type = 'INCOME' AND balance_minor > 0) OR (type = 'EXPENSE' AND balance_minor < 0)))
        ORDER BY local_date DESC, occurred_at DESC, id DESC
        """,
    )
    fun observeCandidates(from: String, personId: String?, includeReviewed: Boolean): Flow<List<CandidateRow>>

    @Query(
        """
        SELECT al.split_share_id AS share_id, al.amount_minor AS amount_minor, s.txn_id AS split_txn_id,
               t.note AS note, cp.name AS cp_name, c.name AS category_name, c.icon AS category_icon, c.tone AS category_tone,
               t.local_date AS local_date
        FROM allocation al
        JOIN split_share sh ON sh.id = al.split_share_id
        JOIN split s ON s.id = sh.split_id
        JOIN txn t ON t.id = s.txn_id
        LEFT JOIN counterparty cp ON cp.id = t.counterparty_id
        LEFT JOIN category c ON c.id = t.category_id
        WHERE al.txn_id = :txnId
        ORDER BY t.occurred_at, t.id
        """,
    )
    fun observePaidBy(txnId: String): Flow<List<PaidShareRow>>

    @Query("DELETE FROM allocation WHERE txn_id = :txnId")
    suspend fun deleteByPayment(txnId: String)

    @Query("DELETE FROM allocation WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE allocation SET amount_minor = :amountMinor WHERE id = :id")
    suspend fun setAmount(id: String, amountMinor: Long)

    @Query("SELECT name FROM account WHERE id = :id")
    suspend fun accountName(id: String): String?

    @Query("UPDATE txn SET attribution = :state, updated_at = :now WHERE id = :txnId")
    suspend fun setState(txnId: String, state: String?, now: Long)

    companion object {
        const val SHARE_LINES = """
            SELECT sh.id AS share_id, s.id AS split_id, t.id AS txn_id, t.note AS note, cp.name AS cp_name,
                   c.name AS category_name, c.icon AS category_icon, c.tone AS category_tone, g.name AS group_name,
                   t.local_date AS local_date, sh.amount_minor AS amount_minor,
                   sh.amount_minor - COALESCE((SELECT SUM(al.amount_minor) FROM allocation al
                       WHERE al.split_share_id = sh.id AND (al.txn_id IS NULL OR al.txn_id <> :exclude)), 0) AS left_minor,
                   COALESCE((SELECT SUM(al.amount_minor) FROM allocation al WHERE al.split_share_id = sh.id AND al.txn_id = :exclude), 0)
                       AS this_minor
            FROM split_share sh
            JOIN split s ON s.id = sh.split_id
            JOIN txn t ON t.id = s.txn_id
            JOIN settings st ON st.id = 1
            LEFT JOIN counterparty cp ON cp.id = t.counterparty_id
            LEFT JOIN category c ON c.id = t.category_id
            LEFT JOIN split_group g ON g.id = s.group_id
            WHERE (:theyOwe AND s.paid_by_counterparty_id = st.self_counterparty_id AND sh.counterparty_id = :personId)
               OR (NOT :theyOwe AND s.paid_by_counterparty_id = :personId AND sh.counterparty_id = st.self_counterparty_id)
            ORDER BY t.occurred_at, t.id
        """
    }
}
