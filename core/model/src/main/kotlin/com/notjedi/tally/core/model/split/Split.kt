package com.notjedi.tally.core.model.split

import com.notjedi.tally.core.model.counterparty.Counterparty
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.ledger.ToneKey
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.money.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID

@JvmInline value class SplitId(val value: String) { companion object { fun new() = SplitId(UUID.randomUUID().toString()) } }

@JvmInline value class GroupId(val value: String) { companion object { fun new() = GroupId(UUID.randomUUID().toString()) } }

enum class SplitMethod { EQUAL, EXACT, PERCENT, SHARES }

/** What you entered in the split editor. Order of people is the display order and the tie-break order. */
sealed interface SplitInput {
    val method: SplitMethod
    val people: List<CounterpartyId>

    data class Equal(override val people: List<CounterpartyId>) : SplitInput {
        override val method get() = SplitMethod.EQUAL
    }

    data class Exact(val amounts: List<Pair<CounterpartyId, Money>>) : SplitInput {
        override val method get() = SplitMethod.EXACT
        override val people get() = amounts.map { it.first }
    }

    /** Percentages must total exactly 100. */
    data class Percent(val percents: List<Pair<CounterpartyId, BigDecimal>>) : SplitInput {
        override val method get() = SplitMethod.PERCENT
        override val people get() = percents.map { it.first }
    }

    /** Weights like 2 : 1 : 1. */
    data class Shares(val shares: List<Pair<CounterpartyId, Int>>) : SplitInput {
        override val method get() = SplitMethod.SHARES
        override val people get() = shares.map { it.first }
    }
}

sealed interface SplitError {
    /** Needs two people, or one person who isn't the payer. */
    data object NotASplit : SplitError
    data object DuplicatePerson : SplitError
    data object Negative : SplitError

    /** Exact amounts don't add up; [left] is what's still unassigned (negative = over). */
    data class ExactMismatch(val left: Money) : SplitError

    data class PercentNot100(val total: BigDecimal) : SplitError
    data object NoShares : SplitError
}

sealed interface SplitResolution {
    /** Resolved amounts in input order. Always sums to the total. */
    data class Ok(val shares: List<Pair<CounterpartyId, Money>>) : SplitResolution
    data class Invalid(val error: SplitError) : SplitResolution
}

/**
 * Turns what you typed into exact paise per person.
 *
 * Equal / % / Shares use the largest-remainder method: everyone gets the floor of their exact fraction,
 * then the leftover paise go one at a time to the biggest remainders. Ties go to the payer first, then
 * input order — so the same input always gives the same split, and the shares always add up to the total.
 */
fun SplitInput.resolve(total: Money, payer: CounterpartyId): SplitResolution {
    if (people.size != people.toSet().size) return SplitResolution.Invalid(SplitError.DuplicatePerson)
    if (people.isEmpty() || (people.size == 1 && people.single() == payer)) return SplitResolution.Invalid(SplitError.NotASplit)
    val currency = total.currency
    return when (this) {
        is SplitInput.Equal -> largestRemainder(total, payer, people.map { it to BigDecimal.ONE })
        is SplitInput.Percent -> {
            if (percents.any { it.second.signum() < 0 }) return SplitResolution.Invalid(SplitError.Negative)
            val sum = percents.fold(BigDecimal.ZERO) { acc, p -> acc + p.second }
            if (sum.compareTo(BigDecimal(100)) != 0) SplitResolution.Invalid(SplitError.PercentNot100(sum))
            else largestRemainder(total, payer, percents)
        }
        is SplitInput.Shares -> {
            if (shares.any { it.second < 0 }) return SplitResolution.Invalid(SplitError.Negative)
            if (shares.sumOf { it.second } == 0) SplitResolution.Invalid(SplitError.NoShares)
            else largestRemainder(total, payer, shares.map { it.first to BigDecimal(it.second) })
        }
        is SplitInput.Exact -> {
            if (amounts.any { it.second.isNegative }) return SplitResolution.Invalid(SplitError.Negative)
            val assigned = amounts.fold(Money.zero(currency)) { acc, p -> acc + p.second }
            val left = total - assigned
            if (!left.isZero) SplitResolution.Invalid(SplitError.ExactMismatch(left)) else SplitResolution.Ok(amounts)
        }
    }
}

/**
 * Splits [total] in proportion to [weights] with the same largest-remainder rule.
 * Used to rescale an Exact split when the transaction amount changes.
 */
fun proportional(total: Money, payer: CounterpartyId, weights: List<Pair<CounterpartyId, BigDecimal>>): SplitResolution =
    if (weights.fold(BigDecimal.ZERO) { a, w -> a + w.second }.signum() == 0) {
        largestRemainder(total, payer, weights.map { it.first to BigDecimal.ONE })
    } else {
        largestRemainder(total, payer, weights)
    }

private fun largestRemainder(total: Money, payer: CounterpartyId, weights: List<Pair<CounterpartyId, BigDecimal>>): SplitResolution {
    val sumW = weights.fold(BigDecimal.ZERO) { acc, w -> acc + w.second }
    val totalMinor = BigDecimal.valueOf(total.minor)
    val exact = weights.map { (_, w) -> totalMinor.multiply(w).divide(sumW, 12, RoundingMode.DOWN) }
    val floors = exact.map { it.setScale(0, RoundingMode.DOWN).longValueExact() }
    var leftover = total.minor - floors.sum()
    val order = weights.indices.sortedWith(
        compareByDescending<Int> { exact[it] - BigDecimal.valueOf(floors[it]) }
            .thenBy { if (weights[it].first == payer) 0 else 1 }
            .thenBy { it },
    )
    val result = floors.toMutableList()
    for (i in order) {
        if (leftover == 0L) break
        result[i] += 1
        leftover--
    }
    return SplitResolution.Ok(weights.mapIndexed { i, (id, _) -> id to Money(result[i], total.currency) })
}

// ---------------------------------------------------------------- read models

data class Group(
    val id: GroupId,
    val name: String,
    val icon: String,
    val tone: ToneKey,
    val defaultMethod: SplitMethod = SplitMethod.EQUAL,
    val members: List<CounterpartyId> = emptyList(),
    val archived: Boolean = false,
)

/** One person's part of a split, with how much of it is still open. */
data class ShareStatus(
    val shareId: String,
    val person: Counterparty,
    val amount: Money,
    /** What's been settled: payments + write-offs. */
    val settled: Money,
    /** The latest payment that settled (part of) it, if any. */
    val lastPayment: TxnId?,
    val rawValue: String?,
) {
    val outstanding: Money get() = amount - settled
    val isSettled: Boolean get() = !outstanding.isPositive
}

data class SplitDetail(
    val id: SplitId,
    val txnId: TxnId,
    val method: SplitMethod,
    val paidBy: Counterparty,
    val group: Group?,
    val total: Money,
    val shares: List<ShareStatus>,
    val selfId: CounterpartyId,
) {
    val paidByMe get() = paidBy.id == selfId
    val myShare: Money get() = shares.firstOrNull { it.person.id == selfId }?.amount ?: Money.zero(total.currency)

    /** Shares that involve you: others' when you paid, yours when someone else did. */
    val relevant: List<ShareStatus>
        get() = if (paidByMe) shares.filter { it.person.id != selfId } else shares.filter { it.person.id == selfId }

    val relevantTotal: Money get() = relevant.fold(Money.zero(total.currency)) { a, s -> a + s.amount }
    val relevantSettled: Money get() = relevant.fold(Money.zero(total.currency)) { a, s -> a + s.settled }

    /** Back what you rebuild the editor from. */
    fun toInput(): SplitInput = when (method) {
        SplitMethod.EQUAL -> SplitInput.Equal(shares.map { it.person.id })
        SplitMethod.EXACT -> SplitInput.Exact(shares.map { it.person.id to it.amount })
        SplitMethod.PERCENT -> SplitInput.Percent(shares.map { it.person.id to (it.rawValue?.toBigDecimalOrNull() ?: BigDecimal.ZERO) })
        SplitMethod.SHARES -> SplitInput.Shares(shares.map { it.person.id to (it.rawValue?.toIntOrNull() ?: 1) })
    }
}

/** Net with one person. Positive = they owe you. */
data class PersonBalance(val person: Counterparty, val balance: Money, val openSplits: Int)

data class NetBalance(val owedToYou: Money, val youOwe: Money, val owedBy: Int, val oweTo: Int) {
    val net: Money get() = owedToYou - youOwe
}

/** Raw value stored for a share so the editor can show what you typed. */
fun SplitInput.rawValueOf(id: CounterpartyId): String? = when (this) {
    is SplitInput.Equal, is SplitInput.Exact -> null
    is SplitInput.Percent -> percents.first { it.first == id }.second.stripTrailingZeros().toPlainString()
    is SplitInput.Shares -> shares.first { it.first == id }.second.toString()
}
