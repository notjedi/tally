package com.notjedi.tally.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.materialkolor.PaletteStyle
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
class ThemePickerTest {

    @get:Rule val compose = createComposeRule()

    private val defaultOptions = ThemeOptions(
        mode = ThemeMode.LIGHT,
        useDynamic = false,
        presetId = "grape",
    )

    @Test fun toggleModeDarkCallsOnChangeWithDarkMode() {
        val changes = mutableListOf<ThemeOptions>()
        compose.setContent {
            TallyTheme(defaultOptions) {
                ThemePicker(
                    options = defaultOptions,
                    dynamicSupported = false,
                    onChange = { changes += it },
                )
            }
        }
        compose.onNodeWithText("Dark").performClick()
        assertThat(changes.last().mode).isEqualTo(ThemeMode.DARK)
    }

    @Test fun dynamicSwitchHiddenWhenDynamicNotSupported() {
        compose.setContent {
            TallyTheme(defaultOptions) {
                ThemePicker(
                    options = defaultOptions,
                    dynamicSupported = false,
                    onChange = {},
                )
            }
        }
        // Switch not shown → node won't exist
        val node = runCatching {
            compose.onNodeWithContentDescription("Dynamic color").fetchSemanticsNode()
        }
        assertThat(node.isFailure).isTrue()
    }

    @Test fun dynamicSwitchShownWhenDynamicSupported() {
        compose.setContent {
            TallyTheme(defaultOptions) {
                ThemePicker(
                    options = defaultOptions,
                    dynamicSupported = true,
                    onChange = {},
                )
            }
        }
        compose.onNodeWithContentDescription("Dynamic color").assertExists()
    }

    @Test fun selectingPresetCallsOnChange() {
        val changes = mutableListOf<ThemeOptions>()
        compose.setContent {
            TallyTheme(defaultOptions) {
                ThemePicker(
                    options = defaultOptions,
                    dynamicSupported = false,
                    onChange = { changes += it },
                )
            }
        }
        compose.onNodeWithContentDescription("Select Forest preset").performClick()
        assertThat(changes.last().presetId).isEqualTo("forest")
    }

    @Test fun toggleAmoledCallsOnChangeWithAmoled() {
        val changes = mutableListOf<ThemeOptions>()
        compose.setContent {
            TallyTheme(defaultOptions) {
                ThemePicker(
                    options = defaultOptions,
                    dynamicSupported = false,
                    onChange = { changes += it },
                )
            }
        }
        compose.onNodeWithContentDescription("AMOLED black").performClick()
        assertThat(changes.last().amoled).isTrue()
    }

    @Test fun paletteStyleSelectorSelectsTonalSpot() {
        val changes = mutableListOf<ThemeOptions>()
        compose.setContent {
            TallyTheme(defaultOptions) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ThemePicker(
                        options = defaultOptions,
                        dynamicSupported = false,
                        onChange = { changes += it },
                    )
                }
            }
        }
        // Scroll to and click "Tonal Spot" in the palette style selector
        compose.onNodeWithText("Tonal Spot").performScrollTo().performClick()
        compose.waitForIdle()
        assertThat(changes).isNotEmpty()
        assertThat(changes.last().paletteStyle).isEqualTo(PaletteStyle.TonalSpot)
    }
}
