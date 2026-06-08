package com.notjedi.tally.ui.tags

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.db.entity.TagEntity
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
class TagsScreenshotTest {

    @get:Rule
    val compose = createComposeRule()

    private val sampleTags = listOf(
        TagEntity(id = 1L, name = "Work", color = 0xFF1E88E5.toInt()),
        TagEntity(id = 2L, name = "Personal", color = 0xFF8E24AA.toInt()),
        TagEntity(id = 3L, name = "Travel", color = 0xFF43A047.toInt()),
        TagEntity(id = 4L, name = "Food", color = 0xFFE53935.toInt()),
        TagEntity(id = 5L, name = "Shopping", color = 0xFFFB8C00.toInt()),
    )

    @Test
    fun tags_list_grapeLight() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                TagsScreen(
                    state = TagsUiState(tags = sampleTags),
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/tags-list-grape-light.png",
        )
    }

    @Test
    fun tags_list_grapeDark() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                TagsScreen(
                    state = TagsUiState(tags = sampleTags),
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/tags-list-grape-dark.png",
        )
    }

    @Test
    fun tags_list_empty() {
        val options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)
        compose.setContent {
            TallyTheme(options) {
                TagsScreen(
                    state = TagsUiState(tags = emptyList()),
                    onEvent = {},
                    onClose = {},
                )
            }
        }
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/tags-list-empty.png",
        )
    }
}
