package com.notjedi.tally.core.repository

import com.notjedi.tally.core.db.dao.CategoryDao
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import kotlinx.coroutines.flow.Flow

class CategoryRepositoryImpl(private val dao: CategoryDao) : CategoryRepository {
    override fun observeTopLevel(): Flow<List<CategoryEntity>> = dao.observeTopLevel()
    override fun observeChildren(parentId: Long): Flow<List<CategoryEntity>> = dao.observeChildren(parentId)
    override suspend fun count(): Int = dao.count()
    override suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived)

    override suspend fun upsert(category: CategoryEntity): SaveResult {
        if (category.parentId != null) {
            val parent = dao.byId(category.parentId)
            if (parent?.parentId != null) {
                return SaveResult.Invalid(listOf(ValidationError.CategoryTooDeep))
            }
        }
        val id = if (category.id == 0L) dao.insert(category)
                 else { dao.update(category); category.id }
        return SaveResult.Ok(id)
    }
}
