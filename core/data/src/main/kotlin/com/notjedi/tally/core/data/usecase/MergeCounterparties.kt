package com.notjedi.tally.core.data.usecase

import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.dao.TxnDao
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import java.time.Clock
import javax.inject.Inject

data class MergePreview(val transactions: Int, val aliases: Int)

/**
 * Folds a duplicate ([remove]) into [keep]: its transactions and aliases move over, the contact link carries
 * over if [keep] has none, and [remove] is deleted. One DB transaction.
 */
class MergeCounterparties @Inject constructor(
    private val dao: CounterpartyDao,
    private val txnDao: TxnDao,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) {
    suspend fun preview(remove: CounterpartyId) =
        MergePreview(txnDao.countForCounterparty(remove.value), dao.aliasesOf(remove.value).size)

    suspend operator fun invoke(keep: CounterpartyId, remove: CounterpartyId, useRemovedNameAndPhoto: Boolean = false) = tx {
        require(keep != remove) { "Can't merge a counterparty into itself" }
        val k = dao.byId(keep.value) ?: error("Not found: $keep")
        val r = dao.byId(remove.value) ?: error("Not found: $remove")
        require(!r.isSelf) { "\"Me\" can't be merged away" }
        require(k.kind == r.kind) { "Can't merge a person with a merchant" }
        val now = clock.millis()

        txnDao.reassignCounterparty(r.id, k.id, now)
        dao.moveAllAliases(r.id, k.id)

        val carryContact = k.contactLookupKey == null && r.contactLookupKey != null
        // Free the unique contact key on the removed row before giving it to the kept one.
        if (carryContact) dao.update(r.copy(contactLookupKey = null, contactId = null))

        dao.update(
            k.copy(
                name = if (useRemovedNameAndPhoto) r.name else k.name,
                nameSource = if (useRemovedNameAndPhoto) r.nameSource else k.nameSource,
                photoPath = if (useRemovedNameAndPhoto) r.photoPath else k.photoPath,
                photoHash = if (useRemovedNameAndPhoto) r.photoHash else k.photoHash,
                photoSource = if (useRemovedNameAndPhoto) r.photoSource else k.photoSource,
                contactLookupKey = if (carryContact) r.contactLookupKey else k.contactLookupKey,
                contactId = if (carryContact) r.contactId else k.contactId,
                contactLinked = if (carryContact) r.contactLinked else k.contactLinked,
                defaultCategoryId = k.defaultCategoryId ?: r.defaultCategoryId,
                updatedAt = now,
            ),
        )
        dao.delete(r.id)
    }
}
