package com.notjedi.tally.core.model.ledger

import com.notjedi.tally.core.model.counterparty.CounterpartyId
import java.time.LocalDate

/** What the Activity list is showing. Empty / null fields mean "no filter". */
data class ActivityFilter(
    val types: Set<TransactionType> = emptySet(),
    val accountId: AccountId? = null,
    /** A parent category also matches its children (the caller expands them). */
    val categoryIds: Set<CategoryId> = emptySet(),
    val counterpartyId: CounterpartyId? = null,
    val from: LocalDate? = null,
    val to: LocalDate? = null,
    val search: String = "",
    val onlySplits: Boolean = false,
    /** Split group id (core:model keeps it as a string to avoid a package cycle). */
    val groupId: String? = null,
) {
    val isEmpty get() = this == ActivityFilter()
}
