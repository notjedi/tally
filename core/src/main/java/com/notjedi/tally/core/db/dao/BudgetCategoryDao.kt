package com.notjedi.tally.core.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import com.notjedi.tally.core.db.entity.BudgetCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetCategoryDao {
    @Upsert suspend fun upsert(budgetCategory: BudgetCategoryEntity)
    @Delete suspend fun delete(budgetCategory: BudgetCategoryEntity)

    @Query("SELECT * FROM budget_category WHERE budgetId = :budgetId")
    fun observeByBudget(budgetId: Long): Flow<List<BudgetCategoryEntity>>

    @Query("SELECT * FROM budget_category WHERE categoryId = :categoryId")
    fun observeByCategory(categoryId: Long): Flow<List<BudgetCategoryEntity>>

    @Query("DELETE FROM budget_category WHERE budgetId = :budgetId")
    suspend fun deleteAllForBudget(budgetId: Long)
}
