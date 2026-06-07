package com.notjedi.tally.design.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class TransactionRowTest {

    @get:Rule val compose = createComposeRule()

    @Test fun rendersMerchantSubtitleAndAmount() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TransactionRow(
                    merchant = "Swiggy",
                    subtitle = "Food • Today",
                    amount = "-₹450",
                    leadingColor = Color(0xFFFF5722),
                    amountColor = Color(0xFFD32F2F),
                    onClick = {},
                )
            }
        }
        compose.onNodeWithText("Swiggy").assertIsDisplayed()
        compose.onNodeWithText("Food • Today").assertIsDisplayed()
        compose.onNodeWithText("-₹450").assertIsDisplayed()
    }

    @Test fun clickFiresOnClick() {
        var clicked = false
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TransactionRow(
                    merchant = "Swiggy",
                    subtitle = "Food • Today",
                    amount = "-₹450",
                    leadingColor = Color(0xFFFF5722),
                    amountColor = Color(0xFFD32F2F),
                    onClick = { clicked = true },
                )
            }
        }
        compose.onNodeWithText("Swiggy").performClick()
        assertThat(clicked).isTrue()
    }

    @Test fun nullOnClickRendersDisplayOnly() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                TransactionRow(
                    merchant = "Salary",
                    subtitle = "Income • Yesterday",
                    amount = "+₹50,000",
                    leadingColor = Color(0xFF4CAF50),
                    amountColor = Color(0xFF2E7D32),
                    onClick = null,
                )
            }
        }
        compose.onNodeWithText("Salary").assertIsDisplayed()
    }
}
