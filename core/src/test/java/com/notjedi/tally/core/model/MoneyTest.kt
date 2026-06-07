package com.notjedi.tally.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MoneyTest {
    @Test fun addsAndSubtracts() {
        assertThat(Money(1000) + Money(234)).isEqualTo(Money(1234))
        assertThat(Money(1234) - Money(34)).isEqualTo(Money(1200))
    }

    @Test fun comparable() {
        assertThat(Money(100) < Money(200)).isTrue()
        assertThat(maxOf(Money(5), Money(9))).isEqualTo(Money(9))
    }

    @Test fun zero() { assertThat(Money.ZERO).isEqualTo(Money(0)) }
}
