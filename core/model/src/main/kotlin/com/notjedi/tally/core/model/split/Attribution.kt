package com.notjedi.tally.core.model.split

import java.math.BigDecimal
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Review state of money that moved with a person. Stored in `txn.attribution`; null = not reviewed yet.
 * DONE: (part of) it settles splits. DISMISSED: you said it's just income / a refund / not a repayment.
 */
enum class AttributionState { DONE, DISMISSED }

/** One open share the money could pay: [left] minor units still owed. Lists are oldest first. */
data class OpenShareRef(val shareId: String, val left: Long)

/** [amount] minor units of the money going to share [shareId]. */
data class Pick(val shareId: String, val amount: Long)

/**
 * A hint shown while you pick. Tally never ticks anything on its own; "Use this" applies [picks].
 * [leftover] = what would still be unassigned after applying it.
 */
data class Suggestion(val picks: List<Pick>, val kind: Kind, val leftover: Long) {
    enum class Kind { EXACT_ONE, EXACT_COMBO, OLDEST_FIRST }
}

/** Subset search looks at this many of the oldest open shares (2^12 = 4,096 combinations). */
const val SUGGEST_COMBO_CAP = 12

/**
 * What to suggest for the part of [amount] that [picked] doesn't cover yet.
 * Order: one share that matches exactly (oldest) → the fewest shares that add up exactly (oldest set) → oldest first.
 * Returns null when nothing is left to cover or there's nothing open.
 */
fun suggest(amount: Long, open: List<OpenShareRef>, picked: Collection<Pick> = emptyList()): Suggestion? {
    val remaining = amount - picked.sumOf { it.amount }
    val taken = picked.map { it.shareId }.toSet()
    val candidates = open.filter { it.left > 0 && it.shareId !in taken }
    if (remaining <= 0 || candidates.isEmpty()) return null

    candidates.firstOrNull { it.left == remaining }?.let {
        return Suggestion(listOf(Pick(it.shareId, it.left)), Suggestion.Kind.EXACT_ONE, 0)
    }
    exactCombo(remaining, candidates.take(SUGGEST_COMBO_CAP))?.let {
        return Suggestion(it.map { s -> Pick(s.shareId, s.left) }, Suggestion.Kind.EXACT_COMBO, 0)
    }
    var left = remaining
    val picks = mutableListOf<Pick>()
    for (s in candidates) {
        if (left <= 0) break
        val take = minOf(s.left, left)
        picks += Pick(s.shareId, take)
        left -= take
    }
    return Suggestion(picks, Suggestion.Kind.OLDEST_FIRST, left)
}

/** Fewest shares first; among equal sizes the lexicographically oldest set wins. */
private fun exactCombo(target: Long, shares: List<OpenShareRef>): List<OpenShareRef>? {
    val n = shares.size
    for (k in 2..n) {
        val idx = IntArray(k) { it }
        while (true) {
            if (idx.sumOf { shares[it].left } == target) return idx.map { shares[it] }
            // next combination in lexicographic order
            var i = k - 1
            while (i >= 0 && idx[i] == n - k + i) i--
            if (i < 0) break
            idx[i]++
            for (j in i + 1 until k) idx[j] = idx[j - 1] + 1
        }
    }
    return null
}

/** What ticking a share fills in: as much of it as the money still covers. Zero once the money is used up (edit to change). */
fun tickAmount(shareLeft: Long, remaining: Long): Long = minOf(shareLeft, remaining.coerceAtLeast(0))

sealed interface AttributionError {
    /** Picks add up to more than the money. */
    data class Over(val by: Long) : AttributionError

    /** A pick is more than what's left on its share. */
    data class ShareOver(val shareId: String) : AttributionError
    data object NotPositive : AttributionError
}

/** Checks picks against the money [amount] and each share's [open] amount left (before this money). */
fun validatePicks(amount: Long, picks: List<Pick>, open: Map<String, Long>): AttributionError? {
    if (picks.any { it.amount <= 0 }) return AttributionError.NotPositive
    picks.firstOrNull { it.amount > (open[it.shareId] ?: 0) }?.let { return AttributionError.ShareOver(it.shareId) }
    val total = picks.sumOf { it.amount }
    return if (total > amount) AttributionError.Over(total - amount) else null
}

// ---------------------------------------------------------------- remind

/** One thing a person owes you, for the reminder text. */
data class RemindItem(val title: String, val amount: String, val date: String?)

/**
 * Builds reminder text and links. Nothing here sends anything: the app opens WhatsApp's own compose screen.
 */
object Remind {
    /** `upi://pay?pa=…&pn=…&am=1140.00&cu=INR&tn=…`. Any UPI app opens it with the amount filled in. */
    fun upiLink(payeeVpa: String, payeeName: String?, amount: BigDecimal, currency: String, note: String?): String = buildString {
        append("upi://pay?pa=").append(enc(payeeVpa.trim()))
        payeeName?.takeIf { it.isNotBlank() }?.let { append("&pn=").append(enc(it.trim())) }
        append("&am=").append(amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
        append("&cu=").append(currency)
        note?.takeIf { it.isNotBlank() }?.let { append("&tn=").append(enc(it.trim().take(50))) }
    }

    fun message(firstName: String, items: List<RemindItem>, total: String, payLink: String?): String = buildString {
        append("Hey ").append(firstName).append(", ")
        if (items.size == 1) {
            val i = items.single()
            append(i.amount).append(" for ").append(i.title)
            i.date?.let { append(" (").append(it).append(")") }
            append('.')
        } else {
            append(total).append(" for ").append(items.size).append(" splits:")
            items.forEach { i -> append("\n• ").append(i.title).append(" ").append(i.amount) }
        }
        payLink?.let { append("\nPay here: ").append(it) }
    }

    /**
     * `https://wa.me/<digits>?text=…` for a phone number, or `https://wa.me/?text=…` (pick a chat) without one.
     * [phone] is normalised to digits; a 10-digit Indian number gets 91 in front.
     */
    fun whatsAppUrl(phone: String?, text: String): String {
        val digits = phone?.filter { it.isDigit() }.orEmpty().let { d ->
            when {
                d.length == 10 -> "91$d"
                d.length == 11 && d.startsWith("0") -> "91${d.drop(1)}"
                else -> d
            }
        }
        return "https://wa.me/$digits?text=${enc(text)}"
    }

    private fun enc(s: String) = URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20")
}

// ---------------------------------------------------------------- read models

/** One share between you and a person, as a list row. [left] = still owed not counting this money; [current] = this money's part. */
data class ShareLine(
    val shareId: String,
    val splitTxnId: com.notjedi.tally.core.model.ledger.TxnId,
    val title: String,
    val groupName: String?,
    val date: java.time.LocalDate,
    val amount: com.notjedi.tally.core.model.money.Money,
    val left: com.notjedi.tally.core.model.money.Money,
    val current: com.notjedi.tally.core.model.money.Money,
    val icon: String?,
    val tone: com.notjedi.tally.core.model.ledger.ToneKey,
    /** The split's note, e.g. "drive". */
    val note: String? = null,
) {
    val ref get() = OpenShareRef(shareId, left.minor)

    /** "Abishek Ayres · drive": title plus the note when it adds something. */
    val label: String get() = note?.trim()?.takeIf { it.isNotEmpty() && !it.equals(title, ignoreCase = true) }?.let { "$title · $it" } ?: title
}

/** Everything the Attribute sheet needs. [incoming] true = money from them (pays shares they owe you). */
data class AttributionPlan(
    val txnId: com.notjedi.tally.core.model.ledger.TxnId,
    val amount: com.notjedi.tally.core.model.money.Money,
    val person: com.notjedi.tally.core.model.counterparty.Counterparty?,
    val incoming: Boolean,
    val accountName: String?,
    val date: java.time.LocalDate,
    /** Open shares (and ones this money already pays), oldest first. */
    val shares: List<ShareLine>,
    val state: AttributionState?,
) {
    val existing: List<Pick> get() = shares.filter { it.current.isPositive }.map { Pick(it.shareId, it.current.minor) }
}

/** Money with a person that may pay back splits. */
data class QueueItem(
    val txnId: com.notjedi.tally.core.model.ledger.TxnId,
    val person: com.notjedi.tally.core.model.counterparty.Counterparty,
    val amount: com.notjedi.tally.core.model.money.Money,
    val allocated: com.notjedi.tally.core.model.money.Money,
    val incoming: Boolean,
    val date: java.time.LocalDate,
    val accountName: String?,
    val state: AttributionState?,
) {
    val unallocated get() = amount - allocated
}

/** Everything open with one person. [net] positive = they owe you. */
data class PersonPending(
    val person: com.notjedi.tally.core.model.counterparty.Counterparty,
    val net: com.notjedi.tally.core.model.money.Money,
    val theyOwe: List<ShareLine>,
    val youOwe: List<ShareLine>,
    val unattributed: List<QueueItem>,
    val settled: List<ShareLine>,
)

/** A split this money paid (the "Settles 2 splits" card). */
data class PaidShare(
    val splitTxnId: com.notjedi.tally.core.model.ledger.TxnId,
    val title: String,
    val amount: com.notjedi.tally.core.model.money.Money,
    val date: java.time.LocalDate,
    val icon: String?,
    val tone: com.notjedi.tally.core.model.ledger.ToneKey,
)
