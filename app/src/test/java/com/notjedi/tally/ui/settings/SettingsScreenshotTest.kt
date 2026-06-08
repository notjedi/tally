package com.notjedi.tally.ui.settings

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
class SettingsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun settings_screen_grape_light() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                SettingsScreen(
                    state = SettingsUiState(
                        themeOptions = options,
                        currencyCode = "INR",
                        dynamicSupported = false,
                    ),
                    onThemeChange = {},
                    onCurrencyChange = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/settings-grape-light.png",
        )
    }

    @Test
    fun settings_screen_grape_dark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                SettingsScreen(
                    state = SettingsUiState(
                        themeOptions = options,
                        currencyCode = "USD",
                        dynamicSupported = false,
                    ),
                    onThemeChange = {},
                    onCurrencyChange = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/settings-grape-dark.png",
        )
    }
}
