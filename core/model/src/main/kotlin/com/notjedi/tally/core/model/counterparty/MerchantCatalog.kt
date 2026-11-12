package com.notjedi.tally.core.model.counterparty

import com.notjedi.tally.core.model.ledger.CategoryId
import java.text.Normalizer

/** Where a catalog merchant operates. India-first app: IN shows for INR users, GLOBAL for everyone. */
enum class MerchantRegion { IN, GLOBAL }

/**
 * A popular merchant Tally knows about before you've ever paid it (bundled catalog).
 * Picking one creates your own merchant with [key] as its logo key; the catalog itself never
 * shows up in People & shops.
 */
data class CatalogMerchant(
    val key: String,
    val name: String,
    val domain: String,
    val categoryId: CategoryId,
    val region: MerchantRegion,
    /** How it appears on statements, SMS or UPI ("SWIGGY", "Bundl Technologies"). */
    val aliases: List<String> = emptyList(),
    val hasLogo: Boolean = false,
)

/** Lower-case, accents and punctuation stripped, single spaces: "McDonald's" → "mcdonalds". */
fun normalizeMerchantName(raw: String): String =
    Normalizer.normalize(raw, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace("&", " and ")
        .replace(Regex("['’.]"), "")
        .replace(Regex("[^a-z0-9]+"), " ")
        .trim()

/** Search and exact matching over the catalog. Pure; the list is loaded by core:data. */
class MerchantCatalog(entries: List<CatalogMerchant>) {
    val all: List<CatalogMerchant> = entries

    private val names: List<Pair<CatalogMerchant, List<String>>> =
        entries.map { m -> m to (listOf(m.name) + m.aliases).map(::normalizeMerchantName).filter { it.isNotEmpty() }.distinct() }

    fun byKey(key: String?): CatalogMerchant? = key?.let { k -> all.firstOrNull { it.key == k } }

    /** Merchants available for a base currency: INR → Indian and global, anything else → global. */
    fun forCurrency(code: String): MerchantCatalog =
        if (code == "INR") this else MerchantCatalog(all.filter { it.region == MerchantRegion.GLOBAL })

    /**
     * Typed search, best first: exact name, then name starts with the query, then any word or
     * alias starts with it, then contains it. Ties keep catalog order (most popular first).
     */
    fun search(query: String, limit: Int = 8): List<CatalogMerchant> {
        val q = normalizeMerchantName(query)
        if (q.isEmpty()) return emptyList()
        val squashed = q.replace(" ", "")
        fun rank(n: String): Int {
            val nn = n.replace(" ", "")
            return when {
                n == q || nn == squashed -> 0
                n.startsWith(q) || nn.startsWith(squashed) -> 1
                n.split(' ').any { it.startsWith(q) } -> 2
                q.length >= 3 && n.contains(q) -> 3
                else -> 9
            }
        }
        return names.mapNotNull { (m, ns) ->
            // Its own name counts a little more than an alias at the same rank.
            val score = minOf(rank(ns.first()) * 2, ns.drop(1).minOfOrNull { rank(it) * 2 + 1 } ?: 99)
            if (score < 18) score to m else null
        }.sortedBy { it.first }.take(limit).map { it.second }
    }

    /** The catalog merchant a name you already use clearly refers to: same name or a known alias. */
    fun exactMatch(name: String): CatalogMerchant? {
        val n = normalizeMerchantName(name)
        if (n.isEmpty()) return null
        val squashed = n.replace(" ", "")
        fun same(x: String) = x == n || x.replace(" ", "") == squashed
        // A merchant's own name beats another's alias ("Swiggy Instamart" vs Swiggy's "SWIGGY INSTAMART").
        return names.firstOrNull { (_, ns) -> same(ns.first()) }?.first
            ?: names.firstOrNull { (_, ns) -> ns.drop(1).any(::same) }?.first
    }
}
