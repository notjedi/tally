package com.notjedi.tally

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SmokeTest {
    @Test fun testInfraWorks() {
        assertThat(listOf(1, 2, 3)).hasSize(3)
    }
}
