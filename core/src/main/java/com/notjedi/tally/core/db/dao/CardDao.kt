package com.notjedi.tally.core.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.notjedi.tally.core.db.entity.CardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Insert suspend fun insert(card: CardEntity): Long
    @Update suspend fun update(card: CardEntity)
    @Delete suspend fun delete(card: CardEntity)

    @Query("SELECT * FROM card WHERE id = :id")
    suspend fun byId(id: Long): CardEntity?

    @Query("SELECT * FROM card ORDER BY id ASC")
    fun observeAll(): Flow<List<CardEntity>>

    @Query("SELECT * FROM card WHERE accountId = :accountId ORDER BY id ASC")
    fun observeByAccount(accountId: Long): Flow<List<CardEntity>>
}
