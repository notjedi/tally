package com.notjedi.tally.design.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.notjedi.tally.design.R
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
class BrandLogoTest {

    @get:Rule val compose = createComposeRule()

    @Test fun singleWordRendersSingleInitial() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                BrandLogo(name = "Zomato", tint = Color(0xFFE23744))
            }
        }
        compose.onNodeWithText("Z").assertIsDisplayed()
    }

    @Test fun twoWordsRenderTwoInitials() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                BrandLogo(name = "HDFC Savings", tint = Color(0xFF004C8F))
            }
        }
        compose.onNodeWithText("HS").assertIsDisplayed()
    }

    @Test fun emojiTakesPrecedenceOverMonogram() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                BrandLogo(name = "Groceries", tint = Color(0xFF66BB6A), emoji = "🛒")
            }
        }
        compose.onNodeWithText("🛒").assertIsDisplayed()
    }

    @Test fun logoResTakesPrecedenceOverMonogram() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                BrandLogo(
                    name = "Netflix",
                    tint = Color(0xFFE50914),
                    logoRes = R.drawable.brand_netflix,
                )
            }
        }
        compose.onNodeWithContentDescription("Netflix").assertIsDisplayed()
        compose.onNodeWithText("N").assertDoesNotExist()
    }

    @Test fun logoResTakesPrecedenceOverEmoji() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                BrandLogo(
                    name = "Netflix",
                    tint = Color(0xFFE50914),
                    emoji = "🎬",
                    logoRes = R.drawable.brand_netflix,
                )
            }
        }
        compose.onNodeWithContentDescription("Netflix").assertIsDisplayed()
        compose.onNodeWithText("🎬").assertDoesNotExist()
    }
}
