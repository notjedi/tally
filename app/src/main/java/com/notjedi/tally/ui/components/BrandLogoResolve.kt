package com.notjedi.tally.ui.components

import androidx.annotation.DrawableRes
import com.notjedi.tally.core.domain.BrandLogoSpec
import com.notjedi.tally.core.domain.BrandRegistry
import com.notjedi.tally.design.components.BrandAssets

/**
 * Bridges `:core` name→slug resolution with the `:design` slug→drawable map. Returns the bundled
 * logo drawable for [name]'s brand, or null (→ BrandLogo renders the monogram). App-level because
 * it depends on both `:core` (domain) and `:design` (resources).
 *
 * Callers that also need the brand tint call [BrandRegistry.brandColorArgb] separately; each runs
 * its own cheap normalized substring scan (no shared state, no `remember` needed at this scale).
 */
@DrawableRes
fun brandLogoRes(name: String?): Int? =
    (BrandRegistry.resolve(name) as? BrandLogoSpec.Logo)?.let { BrandAssets.drawableForSlug(it.slug) }
