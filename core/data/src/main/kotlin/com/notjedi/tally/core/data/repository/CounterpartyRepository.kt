package com.notjedi.tally.core.data.repository

import com.notjedi.tally.core.data.mapper.toEntity
import com.notjedi.tally.core.data.mapper.toModel
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.dao.TxnSql
import com.notjedi.tally.core.database.entity.CounterpartyAliasEntity
import com.notjedi.tally.core.model.counterparty.AliasId
import com.notjedi.tally.core.model.counterparty.AliasKind
import com.notjedi.tally.core.model.counterparty.AliasNormalizer
import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.CounterpartyWithAliases
import com.notjedi.tally.core.model.counterparty.FieldSource
import com.notjedi.tally.core.model.counterparty.toneFor
import com.notjedi.tally.core.model.ledger.CategoryId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import javax.inject.Inject

sealed interface AliasResult {
    data class Added(val id: AliasId) : AliasResult
    data object AlreadyTheirs : AliasResult

    /** The alias belongs to someone else. The UI offers "Move it" or "Merge". */
    data class BelongsToOther(val aliasId: AliasId, val owner: Counterparty) : AliasResult

    data object Invalid : AliasResult
}

interface CounterpartyRepository {
    /** Blank query → recently used. Otherwise name prefix or alias match. Never includes "Me". */
    fun search(query: String, kind: CounterpartyKind? = null, limit: Int = 30): Flow<List<Counterparty>>

    fun observeAll(kind: CounterpartyKind, includeArchived: Boolean = false): Flow<List<Counterparty>>
    fun observe(id: CounterpartyId): Flow<CounterpartyWithAliases?>
    suspend fun get(id: CounterpartyId): Counterparty?

    suspend fun create(name: String, kind: CounterpartyKind, defaultCategoryId: CategoryId? = null): CounterpartyId

    /** Saves edits made by you. A changed name or photo becomes USER-sourced so contacts sync won't overwrite it. */
    suspend fun update(counterparty: Counterparty)

    suspend fun setArchived(id: CounterpartyId, archived: Boolean)

    suspend fun addAlias(id: CounterpartyId, kind: AliasKind, raw: String, source: FieldSource = FieldSource.USER): AliasResult
    suspend fun moveAlias(aliasId: AliasId, to: CounterpartyId)
    suspend fun removeAlias(aliasId: AliasId)
}

class DefaultCounterpartyRepository @Inject constructor(
    private val dao: CounterpartyDao,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) : CounterpartyRepository {

    override fun search(query: String, kind: CounterpartyKind?, limit: Int): Flow<List<Counterparty>> {
        val q = query.trim()
        val match = TxnSql.ftsMatch(q)
        val flow = if (q.isEmpty() || match == null) {
            dao.observeRecent(kind?.name, limit)
        } else {
            dao.observeSearch(match, "%${q.lowercase()}%", kind?.name, limit)
        }
        return flow.map { list -> list.map { it.toModel() } }
    }

    override fun observeAll(kind: CounterpartyKind, includeArchived: Boolean) =
        dao.observeAll(kind.name, includeArchived).map { list -> list.map { it.toModel() } }

    override fun observe(id: CounterpartyId): Flow<CounterpartyWithAliases?> =
        dao.observeWithAliases(id.value).map { row ->
            row?.let { r -> CounterpartyWithAliases(r.counterparty.toModel(), r.aliases.map { it.toModel() }.sortedBy { it.kind }) }
        }

    override suspend fun get(id: CounterpartyId) = dao.byId(id.value)?.toModel()

    override suspend fun create(name: String, kind: CounterpartyKind, defaultCategoryId: CategoryId?): CounterpartyId {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Name is required" }
        val now = clock.millis()
        val cp = Counterparty(
            id = CounterpartyId.new(),
            kind = kind,
            name = clean,
            nameSource = FieldSource.USER,
            tone = toneFor(clean),
            defaultCategoryId = if (kind == CounterpartyKind.MERCHANT) defaultCategoryId else null,
        )
        dao.insert(cp.toEntity(now, now, null))
        return cp.id
    }

    override suspend fun update(counterparty: Counterparty) = tx {
        val existing = dao.byId(counterparty.id.value) ?: error("Counterparty not found")
        val now = clock.millis()
        val nameChanged = existing.name != counterparty.name.trim()
        val photoChanged = existing.photoPath != counterparty.photoPath
        val updated = counterparty.copy(
            nameSource = if (nameChanged) FieldSource.USER else counterparty.nameSource,
            photoSource = if (photoChanged) counterparty.photoPath?.let { FieldSource.USER } else counterparty.photoSource,
            defaultCategoryId = if (counterparty.kind == CounterpartyKind.MERCHANT) counterparty.defaultCategoryId else null,
        )
        dao.update(updated.toEntity(existing.createdAt, now, existing.archivedAt))
    }

    override suspend fun setArchived(id: CounterpartyId, archived: Boolean) {
        val now = clock.millis()
        dao.setArchived(id.value, if (archived) now else null, now)
    }

    override suspend fun addAlias(id: CounterpartyId, kind: AliasKind, raw: String, source: FieldSource): AliasResult {
        val value = AliasNormalizer.normalize(kind, raw) ?: return AliasResult.Invalid
        return tx { insertAliasIfFree(id, kind, value, raw, source) }
    }

    private suspend fun insertAliasIfFree(id: CounterpartyId, kind: AliasKind, value: String, raw: String, source: FieldSource): AliasResult {
        val existing = dao.aliasByValue(kind.name, value)
        return when {
            existing == null -> {
                val aliasId = AliasId.new()
                dao.insertAlias(CounterpartyAliasEntity(aliasId.value, id.value, kind.name, value, raw.trim(), source.name, clock.millis()))
                AliasResult.Added(aliasId)
            }
            existing.counterpartyId == id.value -> AliasResult.AlreadyTheirs
            else -> AliasResult.BelongsToOther(AliasId(existing.id), dao.byId(existing.counterpartyId)!!.toModel())
        }
    }

    override suspend fun moveAlias(aliasId: AliasId, to: CounterpartyId) = dao.moveAlias(aliasId.value, to.value)

    override suspend fun removeAlias(aliasId: AliasId) = dao.deleteAlias(aliasId.value)
}
