package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.dao.TagDao
import com.notjedi.tally.core.db.dao.TransactionTagDao
import com.notjedi.tally.core.db.entity.TagEntity
import com.notjedi.tally.core.db.entity.TransactionTagEntity
import kotlinx.coroutines.flow.Flow

class TagRepositoryImpl(
    private val tagDao: TagDao,
    private val txnTagDao: TransactionTagDao,
) : TagRepository {
    override fun observeAll(): Flow<List<TagEntity>> = tagDao.observeAll()

    override suspend fun upsert(tag: TagEntity): Long =
        if (tag.id == 0L) tagDao.insert(tag)
        else { tagDao.update(tag); tag.id }

    override suspend fun setTransactionTags(transactionId: Long, tagIds: List<Long>) {
        txnTagDao.deleteAllForTransaction(transactionId)
        tagIds.forEach { tagId ->
            txnTagDao.upsert(TransactionTagEntity(transactionId = transactionId, tagId = tagId))
        }
    }
}
