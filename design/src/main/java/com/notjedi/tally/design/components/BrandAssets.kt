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
        "netflix" -> R.drawable.brand_netflix
        else -> null
    }
}
