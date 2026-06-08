package com.notjedi.tally.ui.categories

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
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
class CategoriesScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val sampleNodes = listOf(
        CategoryNodeUi(
            category = CategoryEntity(
                id = 1L, name = "Food", kind = CategoryKind.EXPENSE,
                color = 0xFFE53935.toInt(),
            ),
            children = listOf(
                CategoryEntity(
                    id = 2L, name = "Restaurants", kind = CategoryKind.EXPENSE,
                    parentId = 1L, color = 0xFFF4511E.toInt(),
                ),
                CategoryEntity(
                    id = 3L, name = "Groceries", kind = CategoryKind.EXPENSE,
                    parentId = 1L, color = 0xFFFFB300.toInt(),
                ),
            ),
        ),
        CategoryNodeUi(
            category = CategoryEntity(
                id = 4L, name = "Salary", kind = CategoryKind.INCOME,
                color = 0xFF43A047.toInt(),
            ),
            children = emptyList(),
        ),
    )

    @Test
    fun categories_list_grapeLight() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                CategoriesScreen(
                    state = CategoriesUiState(nodes = sampleNodes),
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/categories-list-grape-light.png",
        )
    }

    @Test
    fun categories_list_grapeDark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                CategoriesScreen(
                    state = CategoriesUiState(nodes = sampleNodes),
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/categories-list-grape-dark.png",
        )
    }

    @Test
    fun categories_list_empty() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                CategoriesScreen(
                    state = CategoriesUiState(nodes = emptyList()),
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/categories-list-empty.png",
        )
    }
}
