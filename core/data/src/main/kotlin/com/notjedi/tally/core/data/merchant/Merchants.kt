package com.notjedi.tally.core.data.merchant

import android.content.Context
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.dao.CounterpartyDao
import com.notjedi.tally.core.database.entity.CounterpartyEntity
import com.notjedi.tally.core.model.counterparty.CatalogMerchant
import com.notjedi.tally.core.model.counterparty.CounterpartyId
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.counterparty.FieldSource
import com.notjedi.tally.core.model.counterparty.MerchantCatalog
import com.notjedi.tally.core.model.counterparty.MerchantRegion
import com.notjedi.tally.core.model.counterparty.normalizeMerchantName
import com.notjedi.tally.core.model.counterparty.toneFor
import com.notjedi.tally.core.model.ledger.CategoryId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Parses the bundled catalog (assets/merchants.json, written by tools/merchants/fetch_logos.py). */
fun parseMerchantCatalog(json: String): MerchantCatalog {
    val arr = JSONArray(json)
    return MerchantCatalog(
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val aliases = o.optJSONArray("aliases")
            CatalogMerchant(
                key = o.getString("key"),
                name = o.getString("name"),
                domain = o.getString("domain"),
                categoryId = CategoryId(o.getString("category")),
                region = if (o.optString("region") == "IN") MerchantRegion.IN else MerchantRegion.GLOBAL,
                aliases = aliases?.let { a -> (0 until a.length()).map(a::getString) }.orEmpty(),
                hasLogo = o.optBoolean("logo"),
            )
        },
    )
}

/** Where the catalog's JSON comes from. The app reads its bundled asset; tests pass their own. */
fun interface MerchantCatalogText {
    fun read(): String
}

/** Loads and parses the catalog once, off the main thread. */
@Singleton
class MerchantCatalogSource @Inject constructor(private val text: MerchantCatalogText) {
    @Volatile private var cached: MerchantCatalog? = null

    suspend fun get(): MerchantCatalog = cached ?: withContext(Dispatchers.IO) {
        cached ?: parseMerchantCatalog(text.read()).also { cached = it }
    }

    companion object {
        const val ASSET = "merchants.json"

        fun fromAssets(context: Context) =
            MerchantCatalogText { context.assets.open(ASSET).bufferedReader().use { it.readText() } }
    }
}

/**
 * The catalog as you use it: suggestions for what you type, and turning a pick into your own merchant.
 * Catalog entries you already have (same logo key, or same name) aren't suggested again.
 */
class MerchantCatalogRepository @Inject constructor(
    private val source: MerchantCatalogSource,
    private val dao: CounterpartyDao,
    private val settings: SettingsRepository,
    private val tx: DatabaseTransactionRunner,
    private val clock: Clock,
) {
    suspend fun catalog(): MerchantCatalog = source.get().forCurrency(settings.current().baseCurrency.code.value)

    suspend fun suggest(query: String, limit: Int = 6): List<CatalogMerchant> {
        if (query.isBlank()) return emptyList()
        val mine = dao.allMerchants()
        val haveKeys = mine.mapNotNull { it.logoKey }.toSet()
        val haveNames = mine.map { normalizeMerchantName(it.name) }.toSet()
        return catalog().search(query, limit + mine.size.coerceAtMost(12))
            .filter { it.key !in haveKeys && normalizeMerchantName(it.name) !in haveNames }
            .take(limit)
    }

    /** Your merchant for a catalog entry: the one you already have, or a new one with its logo and category. */
    suspend fun adopt(entry: CatalogMerchant): CounterpartyId = tx { adoptInTx(entry) }

    private suspend fun adoptInTx(entry: CatalogMerchant): CounterpartyId {
        dao.byLogoKey(entry.key)?.let { return CounterpartyId(it.id) }
        val now = clock.millis()
        val id = UUID.randomUUID().toString()
        dao.insert(
            CounterpartyEntity(
                id = id, kind = CounterpartyKind.MERCHANT.name, name = entry.name, nameSource = FieldSource.BUILTIN.name,
                tone = toneFor(entry.name).name, photoPath = null, photoHash = null, photoSource = null,
                contactLookupKey = null, contactId = null, contactLinked = false, isSelf = false,
                defaultCategoryId = entry.categoryId.value.takeIf { dao.categoryExists(it) },
                logoKey = entry.key, isBuiltin = true, archivedAt = null, createdAt = now, updatedAt = now,
            ),
        )
        return CounterpartyId(id)
    }

    /**
     * One-time pass for merchants you made before the catalog existed: "swiggy" or "Bundl Technologies"
     * picks up Swiggy's logo. Only fills empty logo keys; never renames or recategorises.
     * Returns how many got a logo.
     */
    suspend fun matchExisting(): Int = tx { matchInTx() }

    /** Runs [matchExisting] once per catalog version (a new catalog in an app update matches again). */
    suspend fun matchExistingOnce() {
        if (settings.merchantMatchVersion() >= CATALOG_VERSION) return
        matchExisting()
        settings.setMerchantMatchVersion(CATALOG_VERSION)
    }

    companion object {
        /** Bump when merchants.json changes so existing merchants are matched against the new list. */
        const val CATALOG_VERSION = 1
    }

    private suspend fun matchInTx(): Int {
        val catalog = catalog()
        val mine = dao.allMerchants()
        val taken = mine.mapNotNull { it.logoKey }.toMutableSet()
        // One logo per catalog merchant: a merchant named exactly like it wins over one named by an
        // alias ("Swiggy" over "Bundl Technologies"), then the older one.
        val hits = mine.filter { it.logoKey == null }
            .mapNotNull { m -> catalog.exactMatch(m.name)?.let { hit -> Triple(m, hit, normalizeMerchantName(m.name) != normalizeMerchantName(hit.name)) } }
            .sortedWith(compareBy({ it.third }, { it.first.createdAt }, { it.first.id }))
        var n = 0
        for ((m, hit, _) in hits) {
            if (!taken.add(hit.key)) continue
            dao.setLogoKey(m.id, hit.key, clock.millis())
            n++
        }
        return n
    }
}
