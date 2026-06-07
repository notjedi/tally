package com.notjedi.tally.design.components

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
class SegmentedSelectorTest {

    @get:Rule val compose = createComposeRule()

    @Test fun clickOptionFiresOnSelectWithCorrectIndex() {
        val selected = mutableListOf<Int>()
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                SegmentedSelector(
                    options = listOf("Expense", "Income", "Transfer"),
                    selectedIndex = 0,
                    onSelect = { selected += it },
                )
            }
        }
        compose.onNodeWithText("Income").performClick()
        assertThat(selected).containsExactly(1)
    }

    @Test fun allOptionsAreRendered() {
        compose.setContent {
            TallyTheme(ThemeOptions(mode = ThemeMode.LIGHT, useDynamic = false)) {
                SegmentedSelector(
                    options = listOf("Expense", "Income", "Transfer"),
                    selectedIndex = 0,
                    onSelect = {},
                )
            }
        }
        compose.onNodeWithText("Expense").assertExists()
        compose.onNodeWithText("Income").assertExists()
        compose.onNodeWithText("Transfer").assertExists()
    }
}
