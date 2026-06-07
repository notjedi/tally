package com.notjedi.tally.core.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.notjedi.tally.core.db.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Insert suspend fun insert(budget: BudgetEntity): Long
    @Update suspend fun update(budget: BudgetEntity)
    @Delete suspend fun delete(budget: BudgetEntity)

    @Query("SELECT * FROM budget WHERE id = :id")
    suspend fun byId(id: Long): BudgetEntity?

    @Query("SELECT * FROM budget WHERE archived = 0 ORDER BY name ASC")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budget ORDER BY name ASC")
    fun observeAllIncludingArchived(): Flow<List<BudgetEntity>>
}
