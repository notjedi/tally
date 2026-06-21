package com.notjedi.tally.ui.budgets

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.BudgetKind
import com.notjedi.tally.core.model.BudgetPeriod
import com.notjedi.tally.core.model.BudgetScope
import com.notjedi.tally.core.model.BudgetSide
import com.notjedi.tally.core.model.CategoryKind
import com.notjedi.tally.ui.edittxn.AmountInput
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
class BudgetFormScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val spendingAllMonthlyState = BudgetFormUiState(
        id = 0L,
        name = "Monthly Groceries",
        kind = BudgetKind.SPENDING,
        scope = BudgetScope.ALL,
        side = BudgetSide.EXPENSE,
        amount = AmountInput(500_000L),
        amountText = "₹5,000.00",
        period = BudgetPeriod.MONTHLY,
    )

    private val categoriesScopeState = BudgetFormUiState(
        id = 0L,
        name = "Dining Budget",
        kind = BudgetKind.SPENDING,
        scope = BudgetScope.CATEGORIES,
        side = BudgetSide.EXPENSE,
        amount = AmountInput(200_000L),
        amountText = "₹2,000.00",
        period = BudgetPeriod.MONTHLY,
        allCategories = listOf(
            CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE, icon = "🍽️", color = 0xFF4CAF50.toInt()),
            CategoryEntity(id = 2L, name = "Transport", kind = CategoryKind.EXPENSE, icon = "🚌", color = 0xFF2196F3.toInt()),
            CategoryEntity(id = 3L, name = "Utilities", kind = CategoryKind.EXPENSE, icon = "🧾", color = 0xFFFF9800.toInt()),
        ),
        selectedCategoryIds = setOf(1L, 3L),
    )

    private val rollingPeriodState = BudgetFormUiState(
        id = 0L,
        name = "Rolling Budget",
        kind = BudgetKind.SPENDING,
        scope = BudgetScope.ALL,
        side = BudgetSide.EXPENSE,
        amount = AmountInput(800_000L),
        amountText = "₹8,000.00",
        period = BudgetPeriod.ROLLING,
        rollingMonths = 3,
    )

    @Test
    fun budget_form_spending_all_monthly_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                BudgetFormScreen(
                    state = spendingAllMonthlyState,
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/budget-form-spending-all-monthly-light.png",
        )
    }

    @Test
    fun budget_form_spending_all_monthly_dark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                BudgetFormScreen(
                    state = spendingAllMonthlyState,
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/budget-form-spending-all-monthly-dark.png",
        )
    }

    @Test
    fun budget_form_categories_scope_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                BudgetFormScreen(
                    state = categoriesScopeState,
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/budget-form-categories-scope-light.png",
        )
    }

    @Test
    fun budget_form_rolling_period_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                BudgetFormScreen(
                    state = rollingPeriodState,
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/budget-form-rolling-period-light.png",
        )
    }
}
