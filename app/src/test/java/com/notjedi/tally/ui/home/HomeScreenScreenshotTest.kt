package com.notjedi.tally.ui.home

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.model.TxnType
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
class HomeScreenScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val sampleState = HomeUiState(
        loading = false,
        netBalanceText = "₹45,600.00",
        monthLabel = "June 2026",
        accounts = listOf(
            AccountRowUi(
                id = 1L,
                name = "HDFC Savings",
                balanceText = "₹32,000.00",
                accentColor = 0xFF2196F3.toInt(),
            ),
            AccountRowUi(
                id = 2L,
                name = "Cash",
                balanceText = "₹13,600.00",
                accentColor = 0xFF4CAF50.toInt(),
            ),
        ),
        recent = listOf(
            TxnRowUi(
                id = 1L,
                merchant = "Swiggy",
                subtitle = "Expense",
                amountText = "-₹450.00",
                type = TxnType.EXPENSE,
                leadingColor = 0xFFFF5722.toInt(),
            ),
            TxnRowUi(
                id = 2L,
                merchant = "Salary",
                subtitle = "Income",
                amountText = "+₹50,000.00",
                type = TxnType.INCOME,
                leadingColor = 0xFF4CAF50.toInt(),
            ),
            TxnRowUi(
                id = 3L,
                merchant = "Zomato",
                subtitle = "Expense",
                amountText = "-₹320.00",
                type = TxnType.EXPENSE,
                leadingColor = 0xFFE91E63.toInt(),
            ),
        ),
    )

    @Test
    fun home_grapeLight() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                HomeScreen(state = sampleState)
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/home-grape-light.png",
        )
    }

    @Test
    fun home_grapeDark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                HomeScreen(state = sampleState)
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/home-grape-dark.png",
        )
    }

    @Test
    fun home_emptyState() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                HomeScreen(state = HomeUiState(loading = false, netBalanceText = "₹0.00", monthLabel = "June 2026"))
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/home-empty.png",
        )
    }
}
