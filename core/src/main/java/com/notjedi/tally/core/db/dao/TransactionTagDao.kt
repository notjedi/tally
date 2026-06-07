package com.notjedi.tally.core.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.notjedi.tally.core.db.entity.TransactionTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionTagDao {
    @Upsert suspend fun upsert(transactionTag: TransactionTagEntity)
    @Delete suspend fun delete(transactionTag: TransactionTagEntity)

    @Query("SELECT * FROM txn_tag WHERE transactionId = :transactionId")
    fun observeByTransaction(transactionId: Long): Flow<List<TransactionTagEntity>>

    @Query("SELECT * FROM txn_tag WHERE tagId = :tagId")
    fun observeByTag(tagId: Long): Flow<List<TransactionTagEntity>>

    @Query("DELETE FROM txn_tag WHERE transactionId = :transactionId")
    suspend fun deleteAllForTransaction(transactionId: Long)
}
