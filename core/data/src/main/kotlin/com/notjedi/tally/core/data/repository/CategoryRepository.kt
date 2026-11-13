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

    /** New order for the main categories (or for one main's sub-categories), first to last. */
    suspend fun reorder(ids: List<CategoryId>)

    /** How many transactions and sub-categories use it, for the delete / merge prompts. */
    suspend fun usage(id: CategoryId): CategoryUsage

    /**
     * Moves everything from [from] into [into], then deletes [from]: its transactions, merchant defaults and
     * sub-categories (which move under [into]'s main category). Never deletes a transaction.
     */
    suspend fun merge(from: CategoryId, into: CategoryId)

    /** Deletes a category nothing uses. Otherwise refuses; merge it instead. */
    suspend fun delete(id: CategoryId): Boolean
}

data class CategoryUsage(val transactions: Int, val subCategories: Int) {
    val unused get() = transactions == 0 && subCategories == 0
}

class CategoryRuleException(message: String) : IllegalArgumentException(message)

class DefaultCategoryRepository @Inject constructor(
    private val dao: CategoryDao,
    private val clock: Clock,
    private val tx: com.notjedi.tally.core.database.DatabaseTransactionRunner,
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
            if (dao.childCount(category.id.value) > 0) throw CategoryRuleException("It has its own sub-categories. Move them out first")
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

    override suspend fun reorder(ids: List<CategoryId>) = tx {
        val now = clock.millis()
        ids.forEachIndexed { i, id -> dao.setSortOrder(id.value, i, now) }
    }

    override suspend fun usage(id: CategoryId) = CategoryUsage(dao.txnCount(id.value), dao.childCount(id.value))

    override suspend fun merge(from: CategoryId, into: CategoryId) = tx {
        if (from == into) throw CategoryRuleException("Pick a different category")
        val src = dao.byId(from.value) ?: throw CategoryRuleException("Category not found")
        val dst = dao.byId(into.value) ?: throw CategoryRuleException("Category not found")
        if (src.kind != dst.kind) throw CategoryRuleException("Can only merge into an ${src.kind.lowercase()} category")
        if (dst.parentId == src.id) throw CategoryRuleException("Can't merge into one of its own sub-categories")
        val now = clock.millis()
        dao.moveTransactions(from.value, into.value, now)
        dao.moveMerchantDefaults(from.value, into.value, now)
        // Sub-categories stay one level deep: they move under the target's main category.
        dao.moveChildren(from.value, dst.parentId ?: dst.id, now)
        dao.delete(from.value)
    }

    override suspend fun delete(id: CategoryId): Boolean = tx {
        // Merchants that defaulted to it lose that default (the foreign key sets it to null).
        val unused = usage(id).unused
        if (unused) dao.delete(id.value)
        unused
    }
}
