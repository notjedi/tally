package com.notjedi.tally.ui.about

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
class AboutScreenshotTest {

    @get:Rule val compose = createComposeRule()

    @Test fun about_grape_light() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false)) {
                AboutScreen(onClose = {})
            }
        }
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/about-grape-light.png")
    }

    @Test fun about_grape_dark() {
        compose.setContent {
            TallyTheme(ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false)) {
                AboutScreen(onClose = {})
            }
        }
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/about-grape-dark.png")
    }
}
