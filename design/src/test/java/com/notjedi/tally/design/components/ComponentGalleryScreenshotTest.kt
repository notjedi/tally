package com.notjedi.tally.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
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
class ComponentGalleryScreenshotTest {

    @get:Rule val compose = createComposeRule()

    private val sampleNavItems = listOf(
        NavItem(route = "home", label = "Home", icon = Icons.Default.Home),
        NavItem(route = "accounts", label = "Accounts", icon = Icons.Default.AccountCircle),
        NavItem(route = "budgets", label = "Budgets", icon = Icons.Default.Star),
        NavItem(route = "more", label = "More", icon = Icons.Default.Settings),
    )

    @Composable
    private fun ComponentGallery(label: String) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .width(400.dp)
                    .padding(16.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(16.dp))

                // MoneyText
                Text("MoneyText", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                MoneyText(text = "₹1,234.56", sign = AmountSign.NEGATIVE)
                MoneyText(text = "+₹500.00", sign = AmountSign.POSITIVE)
                MoneyText(text = "₹0.00", sign = AmountSign.NEUTRAL)
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // AmountKeypad
                Text("AmountKeypad", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                AmountKeypad(onDigit = {}, onDecimal = {}, onBackspace = {})
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // SegmentedSelector
                Text("SegmentedSelector", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                SegmentedSelector(
                    options = listOf("Expense", "Income", "Transfer"),
                    selectedIndex = 0,
                    onSelect = {},
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // CategoryChip
                Text("CategoryChip", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                CategoryChip(label = "Food", color = Color(0xFF4CAF50), selected = true, onClick = {})
                CategoryChip(label = "Transport", color = Color(0xFF2196F3), selected = false, onClick = {})
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // BrandLogo — brand monogram (solid) + category emoji (soft)
                Text("BrandLogo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrandLogo(name = "Zomato", tint = Color(0xFFE23744))
                    BrandLogo(name = "HDFC Bank", tint = Color(0xFF004C8F))
                    BrandLogo(name = "Groceries", tint = Color(0xFF66BB6A), emoji = "🛒")
                    BrandLogo(name = "Unknown Merchant", tint = Color(0xFF9E9E9E))
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // AccountCard
                Text("AccountCard", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                AccountCard(
                    name = "HDFC Savings",
                    balance = "₹45,000",
                    accentColor = Color(0xFF2196F3),
                    onClick = {},
                )
                Spacer(Modifier.height(8.dp))
                HorizontalDivider()
                Spacer(Modifier.height(8.dp))

                // TransactionRow
                Text("TransactionRow", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                TransactionRow(
                    merchant = "Swiggy",
                    subtitle = "Food • Today",
                    amount = "-₹450",
                    leadingColor = Color(0xFFFF5722),
                    amountColor = MaterialTheme.colorScheme.error,
                    onClick = {},
                )
                TransactionRow(
                    merchant = "Salary",
                    subtitle = "Income • Yesterday",
                    amount = "+₹50,000",
                    leadingColor = Color(0xFF4CAF50),
                    amountColor = MaterialTheme.colorScheme.tertiary,
                    onClick = {},
                )
            }
        }
    }

    @Test fun grapeLight_componentGallery() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                ComponentGallery(label = "Gallery — Grape Light")
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/gallery-grape-light.png",
        )
    }

    @Test fun catppuccinMocha_componentGallery() {
        val options = ThemeOptions(presetId = "catppuccin", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                ComponentGallery(label = "Gallery — Catppuccin Mocha")
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/gallery-catppuccin-mocha.png",
        )
    }

    @Test fun grapeLight_themePicker() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.width(400.dp),
                ) {
                    ThemePicker(
                        options = options,
                        dynamicSupported = true,
                        onChange = {},
                    )
                }
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/gallery-theme-picker.png",
        )
    }

    @Test fun grapeLight_tallyScaffold() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                TallyScaffold(
                    items = sampleNavItems,
                    selectedRoute = "home",
                    onSelect = {},
                    onFab = {},
                ) {}
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/gallery-tally-scaffold.png",
        )
    }
}
