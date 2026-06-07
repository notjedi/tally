package com.notjedi.tally.design.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.notjedi.tally.design.theme.TallyTheme
import com.notjedi.tally.design.theme.ThemeOptions
import com.notjedi.tally.design.theme.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class MoneyTextTest {

    @get:Rule val compose = createComposeRule()

    @Test fun rendersGivenText() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                MoneyText(text = "₹1,234", sign = AmountSign.NEGATIVE)
            }
        }
        compose.onNodeWithText("₹1,234").assertIsDisplayed()
    }

    @Test fun rendersPositiveAmount() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                MoneyText(text = "+₹500", sign = AmountSign.POSITIVE)
            }
        }
        compose.onNodeWithText("+₹500").assertIsDisplayed()
    }

    @Test fun rendersNeutralAmount() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                MoneyText(text = "₹0", sign = AmountSign.NEUTRAL)
            }
        }
        compose.onNodeWithText("₹0").assertIsDisplayed()
    }
}
