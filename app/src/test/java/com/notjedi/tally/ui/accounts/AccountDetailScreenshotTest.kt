package com.notjedi.tally.ui.accounts

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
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
class AccountDetailScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val bankState = AccountDetailUiState(
        id = 1L,
        name = "HDFC Savings",
        type = AccountType.BANK,
        balanceText = "₹10,000.00",
        accentColor = 0xFF2196F3.toInt(),
        transactions = listOf(
            AccountTxnRowUi(
                id = 1L,
                merchant = "Swiggy",
                subtitle = "Expense",
                amountText = "-₹450.00",
                type = TxnType.EXPENSE,
                leadingColor = 0xFFFF5722.toInt(),
            ),
            AccountTxnRowUi(
                id = 2L,
                merchant = "Salary",
                subtitle = "Income",
                amountText = "+₹50,000.00",
                type = TxnType.INCOME,
                leadingColor = 0xFF4CAF50.toInt(),
            ),
        ),
        cards = listOf(
            CardRowUi(id = 1L, last4 = "1234", network = CardNetwork.VISA, label = null),
        ),
        canAddCard = true,
        loading = false,
    )

    @Test
    fun account_detail_bank_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountDetailScreen(
                    state = bankState,
                    onTxnClick = {},
                    onEdit = {},
                    onBack = {},
                    onAddCard = { _, _ -> },
                    onClearCardErrors = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account-detail-bank-light.png",
        )
    }

    @Test
    fun account_detail_bank_dark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountDetailScreen(
                    state = bankState,
                    onTxnClick = {},
                    onEdit = {},
                    onBack = {},
                    onAddCard = { _, _ -> },
                    onClearCardErrors = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account-detail-bank-dark.png",
        )
    }
}
