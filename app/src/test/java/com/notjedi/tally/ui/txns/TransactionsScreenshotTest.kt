package com.notjedi.tally.ui.txns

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
class TransactionsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val sampleItems = listOf(
        TxnRowUi(
            id = 1L, merchant = "Swiggy", subtitle = "Expense",
            amountText = "-₹450.00", negative = true,
            leadingColor = 0xFFFF5722.toInt(), type = TxnType.EXPENSE,
        ),
        TxnRowUi(
            id = 2L, merchant = "Salary", subtitle = "Income",
            amountText = "+₹50,000.00", negative = false,
            leadingColor = 0xFF4CAF50.toInt(), type = TxnType.INCOME,
        ),
        TxnRowUi(
            id = 3L, merchant = "Transfer", subtitle = "Transfer",
            amountText = "₹1,000.00", negative = false,
            leadingColor = 0xFF9E9E9E.toInt(), type = TxnType.TRANSFER,
        ),
    )

    @Test
    fun transactions_list_grapeLight() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                TransactionsScreen(
                    state = TransactionsUiState(items = sampleItems, loading = false),
                    onEvent = {},
                    onTxnClick = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/transactions-list-grape-light.png",
        )
    }

    @Test
    fun transactions_list_grapeDark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                TransactionsScreen(
                    state = TransactionsUiState(items = sampleItems, loading = false),
                    onEvent = {},
                    onTxnClick = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/transactions-list-grape-dark.png",
        )
    }

    @Test
    fun transactions_list_empty() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                TransactionsScreen(
                    state = TransactionsUiState(items = emptyList(), loading = false),
                    onEvent = {},
                    onTxnClick = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/transactions-list-empty.png",
        )
    }
}
