package com.notjedi.tally.feature.home

import androidx.compose.foundation.layout.Row
import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.designsystem.theme.Tone
import com.notjedi.tally.core.ui.CategoryTile
import com.notjedi.tally.core.ui.TallyPreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Category tiles draw for every kind of icon key (a regression test for a tile that called itself). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h200dp-xhdpi")
class CategoryTileTest {
    @Test
    fun tiles() = captureRoboImage("src/test/screenshots/category_tiles.png") {
        TallyPreview {
            Row {
                CategoryTile("food", Tone.Sun) // original key
                CategoryTile("coffee", Tone.Mint) // Lucide glyph
                CategoryTile("emoji:☕", Tone.Rose) // emoji
                CategoryTile("no-such-icon", Tone.Neutral) // falls back to the grid
            }
        }
    }
}
