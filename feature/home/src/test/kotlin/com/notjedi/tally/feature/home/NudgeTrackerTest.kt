package com.notjedi.tally.feature.home

import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.split.QueueItem
import com.notjedi.tally.core.testing.SampleData
import org.junit.Assert.assertEquals
import org.junit.Test

class NudgeTrackerTest {
    private fun q(id: String) = QueueItem(TxnId(id), SampleData.arjun, SampleData.rs("100"), SampleData.rs("0"), true, SampleData.today, null, null)

    @Test
    fun `a card that leaves stays in its place in the same update`() {
        val stored = mutableMapOf<String, Nudge>()
        val tracker = NudgeTracker { gone -> gone.associate { it.txnId.value to Nudge(it, Leave.INCOME) }.also { stored += it } }
        tracker.merge(listOf(q("a"), q("b"), q("c")), emptyMap())

        val next = tracker.merge(listOf(q("a"), q("c")), emptyMap())
        assertEquals(listOf("a", "b", "c"), next.map { it.item.txnId.value })
        assertEquals(Leave.INCOME, next[1].leaving)

        // The stored map catches up; nothing is reported twice.
        val again = tracker.merge(listOf(q("a"), q("c")), stored)
        assertEquals(listOf("a", "b", "c"), again.map { it.item.txnId.value })
        assertEquals(1, stored.size)

        // Once it's done animating it goes.
        assertEquals(listOf("a", "c"), tracker.merge(listOf(q("a"), q("c")), emptyMap()).map { it.item.txnId.value })
    }

    @Test
    fun `last card leaving keeps its slot at the end`() {
        val tracker = NudgeTracker { gone -> gone.associate { it.txnId.value to Nudge(it, Leave.SETTLED) } }
        tracker.merge(listOf(q("a"), q("b")), emptyMap())
        assertEquals(listOf("a", "b"), tracker.merge(listOf(q("a")), emptyMap()).map { it.item.txnId.value })
    }
}
