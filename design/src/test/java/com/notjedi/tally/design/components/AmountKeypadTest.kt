package com.notjedi.tally.design.components

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.design.theme.TallyTheme
import com.notjedi.tally.design.theme.ThemeMode
import com.notjedi.tally.design.theme.ThemeOptions
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AmountKeypadTest {

    @get:Rule val compose = createComposeRule()

    @Test fun clickDigitEmitsOnDigit() {
        val digits = mutableListOf<Char>()
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                AmountKeypad(
                    onDigit = { digits += it },
                    onDecimal = {},
                    onBackspace = {},
                )
            }
        }
        compose.onNodeWithContentDescription("digit 7").performClick()
        assertThat(digits).containsExactly('7')
    }

    @Test fun clickDecimalEmitsOnDecimal() {
        var decimalCalled = false
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                AmountKeypad(
                    onDigit = {},
                    onDecimal = { decimalCalled = true },
                    onBackspace = {},
                )
            }
        }
        compose.onNodeWithContentDescription("decimal point").performClick()
        assertThat(decimalCalled).isTrue()
    }

    @Test fun clickBackspaceEmitsOnBackspace() {
        var backspaceCalled = false
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                AmountKeypad(
                    onDigit = {},
                    onDecimal = {},
                    onBackspace = { backspaceCalled = true },
                )
            }
        }
        compose.onNodeWithContentDescription("backspace").performClick()
        assertThat(backspaceCalled).isTrue()
    }

    @Test fun allDigitsAreRendered() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                AmountKeypad(onDigit = {}, onDecimal = {}, onBackspace = {})
            }
        }
        ('1'..'9').forEach { d ->
            compose.onNodeWithContentDescription("digit $d").assertExists()
        }
        compose.onNodeWithContentDescription("digit 0").assertExists()
    }
}
