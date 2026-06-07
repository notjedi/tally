package com.notjedi.tally.core.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.notjedi.tally.core.db.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Insert suspend fun insert(tag: TagEntity): Long
    @Update suspend fun update(tag: TagEntity)
    @Delete suspend fun delete(tag: TagEntity)

    @Query("SELECT * FROM tag WHERE id = :id")
    suspend fun byId(id: Long): TagEntity?

    @Query("SELECT * FROM tag ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>
}
