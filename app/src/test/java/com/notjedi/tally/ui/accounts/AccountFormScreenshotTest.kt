package com.notjedi.tally.ui.accounts

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CardNetwork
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
class AccountFormScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val bankState = AccountFormUiState(
        id = 0L,
        name = "HDFC Savings",
        type = AccountType.BANK,
        openingBalanceText = "10000.00",
    )

    private val creditState = AccountFormUiState(
        id = 0L,
        name = "HDFC Credit Card",
        type = AccountType.CREDIT_CARD,
        openingBalanceText = "0.00",
        creditLimitText = "100000.00",
        statementDay = 15,
        dueDay = 5,
        last4 = "1234",
        network = CardNetwork.VISA,
        issuerBank = "HDFC",
    )

    @Test
    fun account_form_bank_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountFormScreen(
                    state = bankState,
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account-form-bank-light.png",
        )
    }

    @Test
    fun account_form_bank_dark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountFormScreen(
                    state = bankState,
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account-form-bank-dark.png",
        )
    }

    @Test
    fun account_form_credit_card_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountFormScreen(
                    state = creditState,
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account-form-credit-light.png",
        )
    }
}
