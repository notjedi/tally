package com.notjedi.tally.design.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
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
class CategoryChipTest {

    @get:Rule val compose = createComposeRule()

    @Test fun rendersLabel() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                CategoryChip(
                    label = "Food",
                    color = Color(0xFF4CAF50),
                    selected = false,
                    onClick = {},
                )
            }
        }
        compose.onNodeWithText("Food").assertIsDisplayed()
    }

    @Test fun clickFiresOnClick() {
        var clicked = false
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                CategoryChip(
                    label = "Food",
                    color = Color(0xFF4CAF50),
                    selected = false,
                    onClick = { clicked = true },
                )
            }
        }
        compose.onNodeWithText("Food").performClick()
        assertThat(clicked).isTrue()
    }

    @Test fun nullOnClickRendersDisplayOnly() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                CategoryChip(
                    label = "Transport",
                    color = Color(0xFF2196F3),
                    selected = true,
                    onClick = null,
                )
            }
        }
        compose.onNodeWithText("Transport").assertIsDisplayed()
    }
}
