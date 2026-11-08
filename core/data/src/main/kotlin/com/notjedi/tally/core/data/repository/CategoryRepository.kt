package com.notjedi.tally.core.data.repository

import com.notjedi.tally.core.data.mapper.toEntity
import com.notjedi.tally.core.data.mapper.toModel
import com.notjedi.tally.core.database.dao.CategoryDao
import com.notjedi.tally.core.model.ledger.Category
import com.notjedi.tally.core.model.ledger.CategoryId
import com.notjedi.tally.core.model.ledger.CategoryKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject

interface CategoryRepository {
    fun observe(kind: CategoryKind, includeArchived: Boolean = false): Flow<List<Category>>
    suspend fun get(id: CategoryId): Category?

    /** Insert or update. Enforces one level of nesting and matching kinds. */
    suspend fun save(category: Category): CategoryId

    suspend fun setArchived(id: CategoryId, archived: Boolean)
}

class CategoryRuleException(message: String) : IllegalArgumentException(message)

class DefaultCategoryRepository @Inject constructor(
    private val dao: CategoryDao,
    private val clock: Clock,
) : CategoryRepository {

    override fun observe(kind: CategoryKind, includeArchived: Boolean): Flow<List<Category>> =
        dao.observe(kind.name, includeArchived).map { list -> list.map { it.toModel() } }

    override suspend fun get(id: CategoryId) = dao.byId(id.value)?.toModel()

    override suspend fun save(category: Category): CategoryId {
        if (category.name.isBlank()) throw CategoryRuleException("Category name is required")
        category.parentId?.let { pid ->
            if (pid == category.id) throw CategoryRuleException("A category can't be its own parent")
            val parent = dao.byId(pid.value) ?: throw CategoryRuleException("Parent not found")
            if (parent.parentId != null) throw CategoryRuleException("Only one level of sub-categories")
            if (parent.kind != category.kind.name) throw CategoryRuleException("Parent must be the same kind")
        }
        val now = clock.millis()
        val existing = dao.byId(category.id.value)
        dao.upsert(category.toEntity(existing?.createdAt ?: now, now, existing?.archivedAt))
        return category.id
    }

    override suspend fun setArchived(id: CategoryId, archived: Boolean) {
        val now = clock.millis()
        dao.setArchived(id.value, if (archived) now else null, now)
    }
}
