package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PresetsTest {
    @Test fun sixSeedPresetsWithUniqueIds() {
        val seeds = Presets.all.filter { it.spec is ThemeSpec.Seed }
        assertThat(seeds).hasSize(6)
        assertThat(seeds.map { it.id }).containsNoDuplicates()
    }
    @Test fun grapeIsTheDefaultSeed() {
        val grape = Presets.byId("grape")
        assertThat(grape).isNotNull()
        assertThat(grape!!.spec).isInstanceOf(ThemeSpec.Seed::class.java)
    }
    @Test fun gruvboxAndCatppuccinAreExplicit() {
        assertThat(Presets.byId("gruvbox")!!.spec).isInstanceOf(ThemeSpec.Explicit::class.java)
        assertThat(Presets.byId("catppuccin")!!.spec).isInstanceOf(ThemeSpec.Explicit::class.java)
    }
}
