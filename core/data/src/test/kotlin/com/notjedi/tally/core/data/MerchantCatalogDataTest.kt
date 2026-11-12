package com.notjedi.tally.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.notjedi.tally.core.data.merchant.MerchantCatalogRepository
import com.notjedi.tally.core.data.merchant.MerchantCatalogSource
import com.notjedi.tally.core.data.merchant.MerchantCatalogText
import com.notjedi.tally.core.data.merchant.parseMerchantCatalog
import com.notjedi.tally.core.data.repository.DefaultCounterpartyRepository
import com.notjedi.tally.core.data.repository.DefaultSettingsRepository
import com.notjedi.tally.core.data.usecase.SeedDefaults
import com.notjedi.tally.core.database.DatabaseTransactionRunner
import com.notjedi.tally.core.database.TallyDatabase
import com.notjedi.tally.core.model.counterparty.CounterpartyKind
import com.notjedi.tally.core.model.ledger.CategoryId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MerchantCatalogDataTest {
    @get:Rule val tmp = TemporaryFolder()

    private val clock = Clock.fixed(Instant.parse("2026-11-12T10:00:00Z"), ZoneId.of("Asia/Kolkata"))
    private val json = """
        [
         {"key": "swiggy", "name": "Swiggy", "domain": "swiggy.com", "category": "cat_food", "region": "IN", "aliases": ["Bundl Technologies"], "logo": true},
         {"key": "swiggy_instamart", "name": "Swiggy Instamart", "domain": "swiggy.com", "category": "cat_groceries", "region": "IN", "aliases": [], "logo": true},
         {"key": "zepto", "name": "Zepto", "domain": "zeptonow.com", "category": "cat_groceries", "region": "IN", "aliases": [], "logo": true},
         {"key": "netflix", "name": "Netflix", "domain": "netflix.com", "category": "cat_entertainment", "region": "GLOBAL", "aliases": [], "logo": true},
         {"key": "odd", "name": "Odd Shop", "domain": "odd.example", "category": "cat_nope", "region": "IN", "aliases": [], "logo": false}
        ]
    """.trimIndent()

    private lateinit var db: TallyDatabase
    private lateinit var people: DefaultCounterpartyRepository
    private lateinit var repo: MerchantCatalogRepository

    @Before
    fun setUp() = runTest {
        db = TallyDatabase.build(ApplicationProvider.getApplicationContext(), inMemory = true)
        val tx = DatabaseTransactionRunner(db)
        val store = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + SupervisorJob())) { tmp.newFile("p.preferences_pb") }
        val settings = DefaultSettingsRepository(db.settingsDao(), store, clock)
        people = DefaultCounterpartyRepository(db.counterpartyDao(), tx, clock)
        SeedDefaults(db.settingsDao(), db.accountDao(), db.categoryDao(), db.counterpartyDao(), tx, clock)(Locale("en", "IN"))
        repo = MerchantCatalogRepository(MerchantCatalogSource(MerchantCatalogText { json }), db.counterpartyDao(), settings, tx, clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `typing suggests popular merchants you don't have yet`() = runTest {
        assertEquals(listOf("swiggy", "swiggy_instamart"), repo.suggest("swig").map { it.key })
        people.create("Swiggy", CounterpartyKind.MERCHANT)
        assertEquals(listOf("swiggy_instamart"), repo.suggest("swig").map { it.key })
        assertTrue(repo.suggest(" ").isEmpty())
    }

    @Test
    fun `picking one creates your merchant with logo and category, once`() = runTest {
        val zepto = repo.catalog().byKey("zepto")!!
        val id = repo.adopt(zepto)
        val cp = people.get(id)!!
        assertEquals("Zepto", cp.name)
        assertEquals("zepto", cp.logoKey)
        assertEquals(CategoryId("cat_groceries"), cp.defaultCategoryId)
        assertTrue(cp.isBuiltin)
        assertEquals(id, repo.adopt(zepto))
        assertTrue(repo.suggest("zep").isEmpty())
    }

    @Test
    fun `unknown category is left empty`() = runTest {
        assertNull(people.get(repo.adopt(repo.catalog().byKey("odd")!!))!!.defaultCategoryId)
    }

    @Test
    fun `existing merchants get logos by name or alias, never twice`() = runTest {
        val a = people.create("swiggy", CounterpartyKind.MERCHANT)
        val b = people.create("Bundl Technologies", CounterpartyKind.MERCHANT)
        val c = people.create("Corner bakery", CounterpartyKind.MERCHANT)
        val d = people.create("Zepto", CounterpartyKind.PERSON) // people never get merchant logos
        assertEquals(1, repo.matchExisting())
        assertEquals("swiggy", people.get(a)!!.logoKey)
        assertNull(people.get(b)!!.logoKey) // Swiggy's logo is already taken by the older one
        assertNull(people.get(c)!!.logoKey)
        assertNull(people.get(d)!!.logoKey)
        assertEquals("swiggy", people.get(a)!!.name) // never renamed
        assertEquals(0, repo.matchExisting())
    }

    @Test
    fun `bundled catalog parses and every entry is usable`() {
        val file = listOf("src/main/assets/merchants.json", "core/data/src/main/assets/merchants.json").map(::File).first { it.exists() }
        val catalog = parseMerchantCatalog(file.readText())
        assertEquals(1000, catalog.all.size)
        assertEquals(catalog.all.size, catalog.all.map { it.key }.toSet().size)
        val seeded = SeedDefaults.DEFAULT_CATEGORIES.map { it.id }.toSet()
        assertTrue(catalog.all.filter { it.categoryId.value !in seeded }.toString(), catalog.all.all { it.categoryId.value in seeded })
        assertEquals("swiggy", catalog.search("swiggy").first().key)
    }
}
