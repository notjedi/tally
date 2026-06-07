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
class AccountCardTest {

    @get:Rule val compose = createComposeRule()

    @Test fun rendersNameAndBalance() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                AccountCard(
                    name = "HDFC Savings",
                    balance = "₹45,000",
                    accentColor = Color(0xFF2196F3),
                    onClick = {},
                )
            }
        }
        compose.onNodeWithText("HDFC Savings").assertIsDisplayed()
        compose.onNodeWithText("₹45,000").assertIsDisplayed()
    }

    @Test fun clickFiresOnClick() {
        var clicked = false
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                AccountCard(
                    name = "HDFC Savings",
                    balance = "₹45,000",
                    accentColor = Color(0xFF2196F3),
                    onClick = { clicked = true },
                )
            }
        }
        compose.onNodeWithText("HDFC Savings").performClick()
        assertThat(clicked).isTrue()
    }

    @Test fun nullOnClickRendersDisplayOnly() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                AccountCard(
                    name = "Cash",
                    balance = "₹1,500",
                    accentColor = Color(0xFF4CAF50),
                    onClick = null,
                )
            }
        }
        compose.onNodeWithText("Cash").assertIsDisplayed()
    }
}
