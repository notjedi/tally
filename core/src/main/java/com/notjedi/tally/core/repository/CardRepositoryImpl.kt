package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.dao.CardDao
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.db.entity.CardEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.model.AccountType
import kotlinx.coroutines.flow.Flow

class CardRepositoryImpl(private val dao: CardDao) : CardRepository {
    override fun observeByAccount(accountId: Long): Flow<List<CardEntity>> =
        dao.observeByAccount(accountId)

    override suspend fun add(card: CardEntity, account: AccountEntity): SaveResult {
        if (account.type != AccountType.BANK) {
            return SaveResult.Invalid(listOf(ValidationError.CardRequiresBankAccount))
        }
        return SaveResult.Ok(dao.insert(card))
    }

    override suspend fun delete(card: CardEntity) = dao.delete(card)
}
