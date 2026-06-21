package com.notjedi.tally.core.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.notjedi.tally.core.db.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert suspend fun insert(category: CategoryEntity): Long
    @Update suspend fun update(category: CategoryEntity)
    @Delete suspend fun delete(category: CategoryEntity)

    @Query("SELECT * FROM category WHERE id = :id")
    suspend fun byId(id: Long): CategoryEntity?

    @Query("UPDATE category SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("SELECT COUNT(*) FROM category")
    suspend fun count(): Int

    /** Removes all categories (txn.categoryId → SET_NULL, budget links → CASCADE). Used to re-seed. */
    @Query("DELETE FROM category")
    suspend fun clear()

    @Query("SELECT * FROM category WHERE archived = 0 ORDER BY sortOrder ASC, name ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE parentId IS NULL AND archived = 0 ORDER BY sortOrder ASC, name ASC")
    fun observeTopLevel(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM category WHERE parentId = :parentId AND archived = 0 ORDER BY sortOrder ASC, name ASC")
    fun observeChildren(parentId: Long): Flow<List<CategoryEntity>>
}
