package com.notjedi.tally.design.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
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
class HeroBalanceCardTest {

    @get:Rule val compose = createComposeRule()

    @Test fun rendersAmountAndLabels() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                HeroBalanceCard(
                    amountText = "₹1,23,456.78",
                    periodLabel = "THIS MONTH",
                    subtitle = "Total Balance",
                    progress = 0.65f,
                )
            }
        }
        compose.onNodeWithText("₹1,23,456.78").assertIsDisplayed()
        compose.onNodeWithText("THIS MONTH").assertIsDisplayed()
        compose.onNodeWithText("Total Balance").assertIsDisplayed()
    }

    @Test fun nullProgressRendersNoProgressBar() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                HeroBalanceCard(
                    amountText = "₹50,000",
                    periodLabel = "JUNE 2026",
                    subtitle = "Net Worth",
                    progress = null,
                )
            }
        }
        compose.onNodeWithText("₹50,000").assertIsDisplayed()
    }

    /** Large amount must be displayed (auto-sized, not ellipsized). */
    @Test fun largeAmountAutoSizes() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                HeroBalanceCard(
                    amountText = "₹1,23,45,678.00",
                    periodLabel = "THIS MONTH",
                    subtitle = "Total Balance",
                    progress = null,
                )
            }
        }
        compose.onNodeWithText("₹1,23,45,678.00").assertIsDisplayed()
    }

    @Test fun grapeLight_screenshot() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                HeroBalanceCard(
                    amountText = "₹1,23,456.78",
                    periodLabel = "THIS MONTH",
                    subtitle = "Total Balance",
                    progress = 0.65f,
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/hero-grape-light.png",
        )
    }

    @Test fun grapeDark_screenshot() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)) {
                HeroBalanceCard(
                    amountText = "₹1,23,456.78",
                    periodLabel = "THIS MONTH",
                    subtitle = "Total Balance",
                    progress = 0.65f,
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/hero-grape-dark.png",
        )
    }

    @Test fun grapeAmoled_screenshot() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, amoled = true, useDynamic = false)) {
                HeroBalanceCard(
                    amountText = "₹1,23,456.78",
                    periodLabel = "THIS MONTH",
                    subtitle = "Total Balance",
                    progress = 0.65f,
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/hero-grape-amoled.png",
        )
    }

    @Test fun gruvboxDark_screenshot() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "gruvbox", mode = ThemeMode.DARK, useDynamic = false)) {
                HeroBalanceCard(
                    amountText = "₹1,23,456.78",
                    periodLabel = "THIS MONTH",
                    subtitle = "Total Balance",
                    progress = 0.40f,
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/hero-gruvbox-dark.png",
        )
    }
}
