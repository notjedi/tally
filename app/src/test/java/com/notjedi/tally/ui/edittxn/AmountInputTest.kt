package com.notjedi.tally.ui.edittxn

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AmountInputTest {

    @Test
    fun `appendDigit builds minor units correctly`() {
        val result = AmountInput()
            .appendDigit('4')
            .appendDigit('2')
            .appendDigit('0')
        assertThat(result.minor).isEqualTo(420L)
    }

    @Test
    fun `backspace removes last digit`() {
        val result = AmountInput(minor = 420).backspace()
        assertThat(result.minor).isEqualTo(42L)
    }

    @Test
    fun `backspace on zero stays zero`() {
        val result = AmountInput(minor = 0).backspace()
        assertThat(result.minor).isEqualTo(0L)
    }

    @Test
    fun `appendDigit ignores non-digit chars`() {
        val result = AmountInput().appendDigit('a')
        assertThat(result.minor).isEqualTo(0L)
    }

    @Test
    fun `appendDigit caps at max limit`() {
        // Build a number that would exceed 99_999_999_999
        var input = AmountInput()
        // 9 pressed 12 times would exceed the cap
        repeat(12) { input = input.appendDigit('9') }
        // Should be capped at 99_999_999_999
        assertThat(input.minor).isAtMost(99_999_999_999L)
    }

    @Test
    fun `single digit entry`() {
        val result = AmountInput().appendDigit('7')
        assertThat(result.minor).isEqualTo(7L)
    }

    @Test
    fun `appendDigit zero works`() {
        val result = AmountInput(minor = 5).appendDigit('0')
        assertThat(result.minor).isEqualTo(50L)
    }
}
