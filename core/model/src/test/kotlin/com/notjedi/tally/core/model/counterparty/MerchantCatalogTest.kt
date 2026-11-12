package com.notjedi.tally.core.model.counterparty

import com.notjedi.tally.core.model.ledger.CategoryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MerchantCatalogTest {
    private fun m(key: String, name: String, region: MerchantRegion = MerchantRegion.IN, aliases: List<String> = emptyList()) =
        CatalogMerchant(key, name, "$key.com", CategoryId("cat_food"), region, aliases)

    private val catalog = MerchantCatalog(
        listOf(
            m("swiggy", "Swiggy", aliases = listOf("SWIGGY", "Bundl Technologies", "SWIGGY INSTAMART")),
            m("swiggy_instamart", "Swiggy Instamart"),
            m("mcdonalds", "McDonald's", MerchantRegion.GLOBAL),
            m("zomato", "Zomato"),
            m("bigbasket", "bigbasket", aliases = listOf("BB Now")),
            m("netflix", "Netflix", MerchantRegion.GLOBAL),
        ),
    )

    @Test fun `normalises punctuation, case and accents`() {
        assertEquals("mcdonalds", normalizeMerchantName("McDonald's"))
        assertEquals("h and m", normalizeMerchantName("H&M"))
        assertEquals("cafe coffee day", normalizeMerchantName("Café Coffee  Day!"))
    }

    @Test fun `search ranks exact, then prefix, then word, then contains`() {
        assertEquals(listOf("swiggy", "swiggy_instamart"), catalog.search("swig").map { it.key })
        assertEquals("swiggy", catalog.search("swiggy").first().key)
        // Its own name beats Swiggy's "SWIGGY INSTAMART" alias.
        assertEquals(listOf("swiggy_instamart", "swiggy"), catalog.search("instamart").map { it.key })
        assertEquals(listOf("mcdonalds"), catalog.search("mcdonald").map { it.key })
        assertEquals(listOf("swiggy"), catalog.search("bundl").map { it.key })
        assertEquals(emptyList<String>(), catalog.search("  ").map { it.key })
    }

    @Test fun `short queries don't match mid-word`() {
        assertEquals(emptyList<String>(), catalog.search("ig").map { it.key })
    }

    @Test fun `exact match by name, alias or spacing`() {
        assertEquals("swiggy", catalog.exactMatch("swiggy")?.key)
        assertEquals("swiggy", catalog.exactMatch("Bundl Technologies")?.key)
        assertEquals("bigbasket", catalog.exactMatch("Big Basket")?.key)
        assertEquals("mcdonalds", catalog.exactMatch("Mc Donalds")?.key)
        assertNull(catalog.exactMatch("Swiggy Genie"))
        // Own name wins over another merchant's alias.
        assertEquals("swiggy_instamart", catalog.exactMatch("Swiggy Instamart")?.key)
    }

    @Test fun `non-INR users only see global merchants`() {
        assertEquals(listOf("mcdonalds", "netflix"), catalog.forCurrency("USD").all.map { it.key })
        assertEquals(6, catalog.forCurrency("INR").all.size)
    }
}
