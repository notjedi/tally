package com.notjedi.tally.core.database.dao

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery

/** Filters for the Activity list. Empty sets / nulls mean "no filter". */
data class TxnQueryFilter(
    val types: Set<String> = emptySet(),
    val accountId: String? = null,
    val categoryIds: Set<String> = emptySet(),
    val counterpartyId: String? = null,
    val fromDate: String? = null,
    val toDate: String? = null,
    /** Free text typed into search. */
    val search: String? = null,
    /** Only split transactions. */
    val onlySplits: Boolean = false,
    val groupId: String? = null,
    /** Amount range to match when the search text looks like a number. */
    val searchAmountMinor: LongRange? = null,
    val limit: Int? = null,
)

/**
 * SQL for transaction lists. One query per list, everything joined (no N+1).
 *
 * Transfer pairs: with no account filter, only the OUT leg of a complete pair is returned, and it carries the
 * IN leg's account as `other_account_*` ("HDFC → Cash"). With an account filter, that account's own leg shows.
 */
object TxnSql {
    const val SELECT_ROW = """
        SELECT t.*,
               c.name AS category_name, c.icon AS category_icon, c.tone AS category_tone, pc.name AS category_parent_name,
               a.name AS account_name, a.currency AS account_currency,
               cp.name AS cp_name, cp.kind AS cp_kind, cp.tone AS cp_tone, cp.photo_path AS cp_photo_path, cp.logo_key AS cp_logo_key,
               ol.account_id AS other_account_id, oa.name AS other_account_name,
               sp.id AS split_id, sp.paid_by_counterparty_id AS split_paid_by,
               (SELECT COUNT(*) FROM split_share x WHERE x.split_id = sp.id) AS split_count,
               (SELECT x.amount_minor FROM split_share x
                 WHERE x.split_id = sp.id AND x.counterparty_id = (SELECT self_counterparty_id FROM settings WHERE id = 1)) AS my_share_minor,
               (SELECT SUM(d.amount_minor) FROM my_debt d WHERE d.split_id = sp.id) AS split_open_minor
        FROM txn t
        LEFT JOIN category c ON c.id = t.category_id
        LEFT JOIN category pc ON pc.id = c.parent_id
        LEFT JOIN account a ON a.id = t.account_id
        LEFT JOIN counterparty cp ON cp.id = t.counterparty_id
        LEFT JOIN txn ol ON ol.transfer_id = t.transfer_id AND ol.id <> t.id
        LEFT JOIN account oa ON oa.id = ol.account_id
        LEFT JOIN split sp ON sp.txn_id = t.id
    """

    const val HIDE_IN_LEG_OF_PAIR = "NOT (t.type = 'TRANSFER' AND t.direction = 'IN' AND ol.id IS NOT NULL)"

    const val ORDER = "ORDER BY t.local_date DESC, t.occurred_at DESC, t.id DESC"

    fun activity(filter: TxnQueryFilter): SupportSQLiteQuery {
        val where = mutableListOf<String>()
        val args = mutableListOf<Any>()

        if (filter.accountId == null) {
            where += HIDE_IN_LEG_OF_PAIR
        } else {
            where += "t.account_id = ?"
            args += filter.accountId
        }
        if (filter.types.isNotEmpty()) {
            where += "t.type IN (${filter.types.joinToString { "?" }})"
            args.addAll(filter.types)
        }
        if (filter.categoryIds.isNotEmpty()) {
            where += "t.category_id IN (${filter.categoryIds.joinToString { "?" }})"
            args.addAll(filter.categoryIds)
        }
        filter.counterpartyId?.let { where += "t.counterparty_id = ?"; args += it }
        if (filter.onlySplits) where += "sp.id IS NOT NULL"
        filter.groupId?.let { where += "sp.group_id = ?"; args += it }
        filter.fromDate?.let { where += "t.local_date >= ?"; args += it }
        filter.toDate?.let { where += "t.local_date <= ?"; args += it }

        val search = filter.search?.trim().orEmpty()
        if (search.isNotEmpty()) {
            val any = mutableListOf<String>()
            val match = ftsMatch(search)
            if (match != null) {
                any += "t.rowid IN (SELECT rowid FROM txn_fts WHERE txn_fts MATCH ?)"
                args += match
                any += "cp.rowid IN (SELECT rowid FROM counterparty_fts WHERE counterparty_fts MATCH ?)"
                args += match
            }
            val like = "%${escapeLike(search)}%"
            any += "c.name LIKE ? ESCAPE '\\'"
            args += like
            any += "a.name LIKE ? ESCAPE '\\'"
            args += like
            any += "t.counterparty_id IN (SELECT counterparty_id FROM counterparty_alias WHERE value LIKE ? ESCAPE '\\')"
            args += "%${escapeLike(search.lowercase())}%"
            filter.searchAmountMinor?.let {
                any += "t.amount_minor BETWEEN ? AND ?"
                args += it.first
                args += it.last
            }
            where += any.joinToString(" OR ", prefix = "(", postfix = ")")
        }

        val sql = buildString {
            append(SELECT_ROW)
            if (where.isNotEmpty()) append(" WHERE ").append(where.joinToString(" AND "))
            append(' ').append(ORDER)
            filter.limit?.let { append(" LIMIT ").append(it) }
        }
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    /** "toit fri" → `toit* fri*` (all prefixes must match). Null when nothing searchable is left. */
    fun ftsMatch(text: String): String? =
        text.split(Regex("\\s+"))
            .map { token -> token.filter { it.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
            .takeIf { it.isNotEmpty() }
            ?.joinToString(" ") { "$it*" }

    private fun escapeLike(s: String) = s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
