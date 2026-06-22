package com.notjedi.tally.design.components

import androidx.annotation.DrawableRes
import com.notjedi.tally.design.R

/**
 * Maps a brand slug (as emitted by `BrandRegistry` in `:core`) to a bundled logo drawable, or null
 * when no asset ships for that slug (caller then falls back to the monogram). This is the single
 * source of truth for *which* logos exist — `:core` only emits slugs and never enumerates filenames.
 *
 * All marks are unmodified, official-color trademarks used nominatively for identification only.
 * See THIRD-PARTY-NOTICES.md for sources and per-mark attribution.
 */
object BrandAssets {
    @DrawableRes
    fun drawableForSlug(slug: String): Int? = when (slug) {
        "airbnb" -> R.drawable.brand_airbnb
        "airtel" -> R.drawable.brand_airtel
        "amazon" -> R.drawable.brand_amazon
        "amazonpay" -> R.drawable.brand_amazonpay
        "amex" -> R.drawable.brand_amex
        "bigbasket" -> R.drawable.brand_bigbasket
        "claude" -> R.drawable.brand_claude
        "dunzo" -> R.drawable.brand_dunzo
        "flipkart" -> R.drawable.brand_flipkart
        "googlepay" -> R.drawable.brand_googlepay
        "hsbc" -> R.drawable.brand_hsbc
        "ikea" -> R.drawable.brand_ikea
        "indigo" -> R.drawable.brand_indigo
        "jio" -> R.drawable.brand_jio
        "kfc" -> R.drawable.brand_kfc
        "mastercard" -> R.drawable.brand_mastercard
        "mcdonalds" -> R.drawable.brand_mcdonalds
        "netflix" -> R.drawable.brand_netflix
        "oyo" -> R.drawable.brand_oyo
        "paytm" -> R.drawable.brand_paytm
        "phonepe" -> R.drawable.brand_phonepe
        "razorpay" -> R.drawable.brand_razorpay
        "spotify" -> R.drawable.brand_spotify
        "starbucks" -> R.drawable.brand_starbucks
        "swiggy" -> R.drawable.brand_swiggy
        "uber" -> R.drawable.brand_uber
        "visa" -> R.drawable.brand_visa
        "vodafone" -> R.drawable.brand_vodafone
        "wazirx" -> R.drawable.brand_wazirx
        "youtube" -> R.drawable.brand_youtube
        "zerodha" -> R.drawable.brand_zerodha
        "zomato" -> R.drawable.brand_zomato
        else -> null
    }
}
