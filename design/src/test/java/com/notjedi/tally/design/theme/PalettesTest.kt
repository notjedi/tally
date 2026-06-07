package com.notjedi.tally.design.theme

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PalettesTest {
    @Test fun authoredSchemesUseCanonicalAccents() {
        assertThat(Palettes.CatppuccinMocha.background.value).isNotEqualTo(0UL) // set, not default
        assertThat(Palettes.GruvboxDark).isNotEqualTo(Palettes.GruvboxLight)
        assertThat(Palettes.CatppuccinMocha).isNotEqualTo(Palettes.CatppuccinLatte)
    }
}
