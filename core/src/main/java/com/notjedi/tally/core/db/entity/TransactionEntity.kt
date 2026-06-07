package com.notjedi.tally.core.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.model.TxnSource
import com.notjedi.tally.core.model.TxnType

@Entity(
    tableName = "txn",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["cardId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("timestamp"), Index("accountId"), Index("categoryId")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TxnType,
    val amountMinor: Money,
    val accountId: Long,
    val toAccountId: Long? = null,
    val cardId: Long? = null,
    val categoryId: Long? = null,
    val timestamp: Long,
    val merchant: String? = null,
    val note: String? = null,
    val source: TxnSource = TxnSource.MANUAL,
    val externalRef: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
