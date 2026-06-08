package com.notjedi.tally.ui.budgets

import androidx.compose.ui.test.junit4.createComposeRule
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
class BudgetsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val sampleItems = listOf(
        BudgetRowUi(
            id = 1L,
            name = "Monthly Groceries",
            amountText = "₹5,000.00",
            subtitle = "SPENDING · MONTHLY · ALL",
        ),
        BudgetRowUi(
            id = 2L,
            name = "Dining Out",
            amountText = "₹2,000.00",
            subtitle = "SPENDING · MONTHLY · CATEGORIES",
        ),
        BudgetRowUi(
            id = 3L,
            name = "Emergency Fund",
            amountText = "₹10,000.00",
            subtitle = "SAVINGS · ROLLING · MANUAL",
        ),
    )

    @Test
    fun budgets_list_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                BudgetsScreen(
                    state = BudgetsUiState(items = sampleItems, loading = false),
                    onItem = {},
                    onAdd = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/budgets-list-light.png",
        )
    }

    @Test
    fun budgets_list_dark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                BudgetsScreen(
                    state = BudgetsUiState(items = sampleItems, loading = false),
                    onItem = {},
                    onAdd = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/budgets-list-dark.png",
        )
    }

    @Test
    fun budgets_list_empty() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                BudgetsScreen(
                    state = BudgetsUiState(items = emptyList(), loading = false),
                    onItem = {},
                    onAdd = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/budgets-list-empty.png",
        )
    }
}
