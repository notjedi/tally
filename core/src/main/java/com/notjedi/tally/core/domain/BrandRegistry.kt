package com.notjedi.tally.core.domain

/**
 * Resolves a bank or merchant name to a [BrandLogoSpec]: either a known brand (a stable [slug]
 * + signature color) or a plain monogram. Pure, offline, KISS — a curated alias map matched by
 * normalized substring (longest fragment first so a short key never shadows a specific one).
 *
 * The slug is resolved to a real logo drawable by the `:design` layer (`BrandAssets`); `:core`
 * intentionally holds no Android resource ids (it does not, and must not, depend on `:design`).
 * Brand colors are not trademarks; logo images are nominative-use marks bundled in `:design`.
 */
object BrandRegistry {

    private data class Brand(val key: String, val argb: Int, val slug: String)

    private fun b(key: String, argb: Long, slug: String) = Brand(key, argb.toInt(), slug)

    private val brands: List<Brand> = listOf(
        // Food & delivery
        b("zomato", 0xFFE23744, "zomato"), b("swiggy", 0xFFFC8019, "swiggy"),
        b("blinkit", 0xFFF8CB46, "blinkit"), b("zepto", 0xFF7C3AED, "zepto"),
        b("instamart", 0xFFFC8019, "instamart"), b("dunzo", 0xFF00D085, "dunzo"),
        b("bigbasket", 0xFF84C225, "bigbasket"), b("dominos", 0xFF006491, "dominos"),
        b("mcdonald", 0xFFFFC72C, "mcdonalds"), b("starbucks", 0xFF00704A, "starbucks"),
        b("kfc", 0xFFA8252C, "kfc"),
        // Payments / fintech
        b("phonepe", 0xFF5F259F, "phonepe"), b("paytm", 0xFF00BAF2, "paytm"),
        b("google pay", 0xFF4285F4, "googlepay"), b("gpay", 0xFF4285F4, "googlepay"),
        b("amazon pay", 0xFFFF9900, "amazonpay"), b("cred", 0xFF1F1F1F, "cred"),
        b("razorpay", 0xFF0C2451, "razorpay"), b("mobikwik", 0xFF2D2E83, "mobikwik"),
        b("freecharge", 0xFFF7A800, "freecharge"), b("slice", 0xFF6C5CE7, "slice"),
        b("lazypay", 0xFF22C55E, "lazypay"),
        // Shopping
        b("amazon", 0xFFFF9900, "amazon"), b("flipkart", 0xFF2874F0, "flipkart"),
        b("myntra", 0xFFFF3F6C, "myntra"), b("ajio", 0xFF2C4152, "ajio"),
        b("nykaa", 0xFFE80071, "nykaa"), b("meesho", 0xFF9F2089, "meesho"),
        b("tata cliq", 0xFFD51C29, "tatacliq"), b("jiomart", 0xFF008ECC, "jiomart"),
        b("ikea", 0xFF0058A3, "ikea"), b("decathlon", 0xFF0082C3, "decathlon"),
        // Transport / travel
        b("uber", 0xFF000000, "uber"), b("ola", 0xFF7CB342, "ola"),
        b("rapido", 0xFFFFD200, "rapido"), b("irctc", 0xFF213E80, "irctc"),
        b("makemytrip", 0xFFEB2026, "makemytrip"), b("redbus", 0xFFD84E55, "redbus"),
        b("indigo", 0xFF09206B, "indigo"), b("vistara", 0xFF49216B, "vistara"),
        b("goibibo", 0xFFEB6100, "goibibo"), b("airbnb", 0xFFFF5A5F, "airbnb"),
        b("oyo", 0xFFEE2E24, "oyo"),
        // Investing
        b("groww", 0xFF00D09C, "groww"), b("zerodha", 0xFF387ED1, "zerodha"),
        b("upstox", 0xFF5C2D91, "upstox"), b("coindcx", 0xFF2F80ED, "coindcx"),
        b("wazirx", 0xFF3067F0, "wazirx"),
        // Streaming / subscriptions
        b("netflix", 0xFFE50914, "netflix"), b("spotify", 0xFF1DB954, "spotify"),
        b("youtube", 0xFFFF0000, "youtube"), b("hotstar", 0xFF1F80E0, "hotstar"),
        b("prime video", 0xFF1399FF, "primevideo"), b("jiocinema", 0xFFFF0033, "jiocinema"),
        b("zee5", 0xFF8230C6, "zee5"), b("chatgpt", 0xFF10A37F, "openai"), // shares OpenAI mark
        b("openai", 0xFF10A37F, "openai"), b("claude", 0xFFD97757, "claude"),
        // Telecom / utilities
        b("airtel", 0xFFE40000, "airtel"), b("jio", 0xFF0A2885, "jio"),
        b("vodafone", 0xFFE60000, "vodafone"), b("bsnl", 0xFFE9501B, "bsnl"),
        // Banks & cards
        b("hdfc", 0xFF004C8F, "hdfc"), b("icici", 0xFFAE282E, "icici"),
        b("state bank", 0xFF22409A, "sbi"), b("sbi", 0xFF22409A, "sbi"),
        b("axis", 0xFF97144D, "axis"), b("kotak", 0xFF003874, "kotak"),
        b("yes bank", 0xFF00518F, "yesbank"), b("punjab national", 0xFF60116E, "pnb"),
        b("pnb", 0xFF60116E, "pnb"), b("bank of baroda", 0xFFF4811F, "bankofbaroda"),
        b("canara", 0xFF00573F, "canara"), b("idfc", 0xFF9C1D27, "idfc"),
        b("indusind", 0xFF9B1B30, "indusind"), b("federal", 0xFF003366, "federalbank"),
        b("rbl", 0xFFE31837, "rbl"), b("citi", 0xFF003B70, "citi"),
        b("hsbc", 0xFFDB0011, "hsbc"), b("standard chartered", 0xFF00A14B, "standardchartered"),
        b("american express", 0xFF2671B9, "amex"), b("amex", 0xFF2671B9, "amex"),
        b("visa", 0xFF1A1F71, "visa"), b("mastercard", 0xFFEB001B, "mastercard"),
        b("rupay", 0xFF097DC6, "rupay"), b("au small", 0xFF8A1538, "aubank"),
        b("bandhan", 0xFFE5202E, "bandhanbank"),
    ).sortedByDescending { it.key.length }

    /** Resolve [name] to a logo spec. Known brand → [BrandLogoSpec.Logo]; else monogram. */
    fun resolve(name: String?): BrandLogoSpec {
        val normalized = normalize(name) ?: return BrandLogoSpec.Monogram(colorArgb = null)
        val match = brands.firstOrNull { brand ->
            // Don't let "credit"/"credited" in SMS text false-match the "cred" app.
            if (brand.key == "cred" && normalized.contains("credit")) false
            else normalized.contains(brand.key)
        } ?: return BrandLogoSpec.Monogram(colorArgb = null)
        return BrandLogoSpec.Logo(slug = match.slug, colorArgb = match.argb)
    }

    /** Brand signature color (ARGB) if [name] matches a known brand, else null. */
    fun brandColorArgb(name: String?): Int? = resolve(name).colorArgb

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

/** What a name resolves to: a known-brand logo (slug + color) or a plain monogram. */
sealed interface BrandLogoSpec {
    /** Resolved brand color (ARGB), or null when no brand matched. */
    val colorArgb: Int?

    /** A known brand. `:design` maps [slug] → a drawable (monogram fallback if absent). */
    data class Logo(val slug: String, override val colorArgb: Int) : BrandLogoSpec

    /** No brand matched; render initials of the name. colorArgb null → caller picks a fallback. */
    data class Monogram(override val colorArgb: Int?) : BrandLogoSpec
}
