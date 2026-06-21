package com.notjedi.tally.ui.edittxn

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
class AddEditTxnScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val sampleExpenseState = AddEditTxnUiState(
        id = 0L,
        type = com.notjedi.tally.core.model.TxnType.EXPENSE,
        amount = AmountInput(minor = 45000L),
        amountText = "₹450.00",
        accountId = 1L,
        accountName = "HDFC Savings",
        categoryName = "Food & Dining",
        categoryColor = 0xFFEF5350.toInt(),
        categoryIcon = "🍽️",
        merchant = "Swiggy",
        note = "Swiggy order",
    )

    private val sampleNewState = AddEditTxnUiState(
        id = 0L,
        type = com.notjedi.tally.core.model.TxnType.EXPENSE,
        amount = AmountInput(),
        amountText = "₹0.00",
    )

    @Test
    fun addEditTxn_expense_grapeLight() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AddEditTxnScreen(
                    state = sampleExpenseState,
                    onEvent = {},
                    onClose = {},
                    childrenOf = { emptyList() },
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/add-edit-txn-expense-grape-light.png",
        )
    }

    @Test
    fun addEditTxn_expense_grapeDark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AddEditTxnScreen(
                    state = sampleExpenseState,
                    onEvent = {},
                    onClose = {},
                    childrenOf = { emptyList() },
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/add-edit-txn-expense-grape-dark.png",
        )
    }

    @Test
    fun addEditTxn_new_empty() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AddEditTxnScreen(
                    state = sampleNewState,
                    onEvent = {},
                    onClose = {},
                    childrenOf = { emptyList() },
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/add-edit-txn-new-grape-light.png",
        )
    }
}
