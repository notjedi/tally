package com.notjedi.tally.core.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import com.notjedi.tally.core.db.entity.TransactionBudgetTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionBudgetTagDao {
    @Upsert suspend fun upsert(tag: TransactionBudgetTagEntity)
    @Delete suspend fun delete(tag: TransactionBudgetTagEntity)

    @Query("SELECT * FROM txn_budget_tag WHERE transactionId = :transactionId")
    fun observeByTransaction(transactionId: Long): Flow<List<TransactionBudgetTagEntity>>

    @Query("SELECT * FROM txn_budget_tag WHERE budgetId = :budgetId")
    fun observeByBudget(budgetId: Long): Flow<List<TransactionBudgetTagEntity>>
}
