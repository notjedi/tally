package com.notjedi.tally.ui.accounts

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.model.AccountType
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
class AccountsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val sampleAssets = listOf(
        AccountRowUi(
            id = 1L,
            name = "HDFC Savings",
            balanceText = "₹10,000.00",
            accentColor = 0xFF2196F3.toInt(),
            type = AccountType.BANK,
        ),
        AccountRowUi(
            id = 2L,
            name = "Cash",
            balanceText = "₹500.00",
            accentColor = 0xFF4CAF50.toInt(),
            type = AccountType.CASH,
        ),
    )

    private val sampleLiabilities = listOf(
        AccountRowUi(
            id = 3L,
            name = "HDFC Credit",
            balanceText = "₹15,000.00",
            accentColor = 0xFFE91E63.toInt(),
            type = AccountType.CREDIT_CARD,
        ),
    )

    @Test
    fun accounts_list_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountsScreen(
                    state = AccountsUiState(
                        assets = sampleAssets,
                        liabilities = sampleLiabilities,
                        netWorthText = "₹-4,500.00",
                        loading = false,
                    ),
                    onAccountClick = {},
                    onAdd = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/accounts-list-light.png",
        )
    }

    @Test
    fun accounts_list_dark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountsScreen(
                    state = AccountsUiState(
                        assets = sampleAssets,
                        liabilities = sampleLiabilities,
                        netWorthText = "₹-4,500.00",
                        loading = false,
                    ),
                    onAccountClick = {},
                    onAdd = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/accounts-list-dark.png",
        )
    }

    @Test
    fun accounts_list_empty() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                AccountsScreen(
                    state = AccountsUiState(
                        assets = emptyList(),
                        liabilities = emptyList(),
                        netWorthText = "",
                        loading = false,
                    ),
                    onAccountClick = {},
                    onAdd = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/accounts-list-empty.png",
        )
    }
}
