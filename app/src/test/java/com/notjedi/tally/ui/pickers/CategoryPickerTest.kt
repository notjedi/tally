package com.notjedi.tally.ui.pickers

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.CategoryKind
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
class CategoryPickerTest {

    @get:Rule
    val compose = createComposeRule()

    private val food = CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE)
    private val groceries = CategoryEntity(id = 2L, parentId = 1L, name = "Groceries", kind = CategoryKind.EXPENSE)
    private val dining = CategoryEntity(id = 3L, parentId = 1L, name = "Dining", kind = CategoryKind.EXPENSE)
    private val transport = CategoryEntity(id = 4L, name = "Transport", kind = CategoryKind.EXPENSE)

    private val topLevel = listOf(food, transport)
    private fun childrenOf(parentId: Long): List<CategoryEntity> = when (parentId) {
        1L -> listOf(groceries, dining)
        else -> emptyList()
    }

    @Test
    fun `top-level categories are visible`() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                CategoryPickerSheet(
                    topLevel = topLevel,
                    childrenOf = ::childrenOf,
                    onPick = {},
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Food").assertIsDisplayed()
        compose.onNodeWithText("Transport").assertIsDisplayed()
    }

    @Test
    fun `tapping parent shows children`() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                CategoryPickerSheet(
                    topLevel = topLevel,
                    childrenOf = ::childrenOf,
                    onPick = {},
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Food").performClick()
        compose.onNodeWithText("Groceries").assertIsDisplayed()
        compose.onNodeWithText("Dining").assertIsDisplayed()
    }

    @Test
    fun `tapping a child fires onPick with correct id`() {
        val picked = mutableListOf<Long?>()
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                CategoryPickerSheet(
                    topLevel = topLevel,
                    childrenOf = ::childrenOf,
                    onPick = { picked.add(it) },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Food").performClick()
        compose.onNodeWithText("Groceries").performClick()

        assertThat(picked).containsExactly(2L)
    }

    @Test
    fun `uncategorized option fires onPick with null`() {
        val picked = mutableListOf<Long?>()
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                CategoryPickerSheet(
                    topLevel = topLevel,
                    childrenOf = ::childrenOf,
                    onPick = { picked.add(it) },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Uncategorized").performClick()

        assertThat(picked).containsExactly(null)
    }
}
