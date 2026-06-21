package com.notjedi.tally.core.domain

/**
 * Resolves a bank or merchant name to its signature brand color.
 *
 * Pure + offline + KISS: a curated alias map of brand-name fragments → ARGB color, matched by
 * normalized substring (longest fragment first so a short key never shadows a specific one).
 * Brand *colors* are not trademarks, so this is safe to ship and needs no asset bundle; real brand
 * logo *images* are a future drop-in (extend the map with name → drawable, audited per-mark).
 *
 * The same registry serves bank accounts (issuer/name) and transaction merchants — both reduce to
 * "given a messy name, what color identifies it?". Returns null when nothing matches, letting the
 * caller fall back to a category/accent color and a plain monogram.
 */
object BrandRegistry {

    private data class Brand(val key: String, val argb: Int)

    private val brands: List<Brand> = listOf(
        // Food & delivery
        "zomato" to 0xFFE23744, "swiggy" to 0xFFFC8019, "blinkit" to 0xFFF8CB46,
        "zepto" to 0xFF7C3AED, "instamart" to 0xFFFC8019, "dunzo" to 0xFF00D085,
        "bigbasket" to 0xFF84C225, "dominos" to 0xFF006491, "mcdonald" to 0xFFFFC72C,
        "starbucks" to 0xFF00704A, "kfc" to 0xFFA8252C,
        // Payments / fintech
        "phonepe" to 0xFF5F259F, "paytm" to 0xFF00BAF2, "google pay" to 0xFF4285F4,
        "gpay" to 0xFF4285F4, "amazon pay" to 0xFFFF9900, "cred" to 0xFF1F1F1F,
        "razorpay" to 0xFF0C2451, "mobikwik" to 0xFF2D2E83, "freecharge" to 0xFFF7A800,
        "slice" to 0xFF6C5CE7, "lazypay" to 0xFF22C55E,
        // Shopping
        "amazon" to 0xFFFF9900, "flipkart" to 0xFF2874F0, "myntra" to 0xFFFF3F6C,
        "ajio" to 0xFF2C4152, "nykaa" to 0xFFE80071, "meesho" to 0xFF9F2089,
        "tata cliq" to 0xFFD51C29, "jiomart" to 0xFF008ECC, "ikea" to 0xFF0058A3,
        "decathlon" to 0xFF0082C3,
        // Transport / travel
        "uber" to 0xFF000000, "ola" to 0xFF7CB342, "rapido" to 0xFFFFD200,
        "irctc" to 0xFF213E80, "makemytrip" to 0xFFEB2026, "redbus" to 0xFFD84E55,
        "indigo" to 0xFF09206B, "vistara" to 0xFF49216B, "goibibo" to 0xFFEB6100,
        "airbnb" to 0xFFFF5A5F, "oyo" to 0xFFEE2E24,
        // Investing
        "groww" to 0xFF00D09C, "zerodha" to 0xFF387ED1, "upstox" to 0xFF5C2D91,
        "coindcx" to 0xFF2F80ED, "wazirx" to 0xFF3067F0,
        // Streaming / subscriptions
        "netflix" to 0xFFE50914, "spotify" to 0xFF1DB954, "youtube" to 0xFFFF0000,
        "hotstar" to 0xFF1F80E0, "prime video" to 0xFF1399FF, "jiocinema" to 0xFFFF0033,
        "zee5" to 0xFF8230C6, "chatgpt" to 0xFF10A37F, "openai" to 0xFF10A37F,
        "claude" to 0xFFD97757,
        // Telecom / utilities
        "airtel" to 0xFFE40000, "jio" to 0xFF0A2885, "vodafone" to 0xFFE60000,
        "bsnl" to 0xFFE9501B,
        // Banks & cards
        "hdfc" to 0xFF004C8F, "icici" to 0xFFAE282E, "state bank" to 0xFF22409A,
        "sbi" to 0xFF22409A, "axis" to 0xFF97144D, "kotak" to 0xFF003874,
        "yes bank" to 0xFF00518F, "punjab national" to 0xFF60116E, "pnb" to 0xFF60116E,
        "bank of baroda" to 0xFFF4811F, "canara" to 0xFF00573F, "idfc" to 0xFF9C1D27,
        "indusind" to 0xFF9B1B30, "federal" to 0xFF003366, "rbl" to 0xFFE31837,
        "citi" to 0xFF003B70, "hsbc" to 0xFFDB0011, "standard chartered" to 0xFF00A14B,
        "american express" to 0xFF2671B9, "amex" to 0xFF2671B9, "visa" to 0xFF1A1F71,
        "mastercard" to 0xFFEB001B, "rupay" to 0xFF097DC6, "au small" to 0xFF8A1538,
        "bandhan" to 0xFFE5202E,
    ).map { (key, argb) -> Brand(key, argb.toInt()) }
        .sortedByDescending { it.key.length }

    /** Brand signature color (ARGB) if [name] matches a known brand, else null. */
    fun brandColorArgb(name: String?): Int? {
        val normalized = normalize(name) ?: return null
        return brands.firstOrNull { brand ->
            // Don't let "credit"/"credited" in SMS text false-match the "cred" app.
            if (brand.key == "cred" && normalized.contains("credit")) false
            else normalized.contains(brand.key)
        }?.argb
    }

    /** Lowercased, de-noised bank/merchant string suitable for substring matching. */
    private fun normalize(name: String?): String? {
        val raw = name?.trim()?.lowercase() ?: return null
        if (raw.isEmpty()) return null
        val cleaned = raw
            .replace(Regex("^(upi|pos|neft|imps|ach)[\\s/-]+"), "")
            .replace(Regex("@\\S+"), " ")            // VPA handles e.g. @okhdfcbank
            .replace(Regex("[*x]\\d{2,}"), " ")      // masked card / reference numbers
            .replace(Regex("\\b(pvt|ltd|limited|inc|llp)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifEmpty { null }
    }
}
