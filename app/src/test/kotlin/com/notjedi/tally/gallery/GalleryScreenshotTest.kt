package com.notjedi.tally.gallery

import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the full design-system gallery in light and dark.
 * Record: ./gradlew :app:testDebugUnitTest -Proborazzi.record=true
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h3900dp-xhdpi")
class GalleryScreenshotTest {

    @Test
    fun galleryLight() = captureRoboImage("src/test/screenshots/gallery_light.png") {
        TallyTheme(darkTheme = false) { DesignSystemGallery(dark = false, onToggleTheme = {}) }
    }

    @Test
    fun galleryDark() = captureRoboImage("src/test/screenshots/gallery_dark.png") {
        TallyTheme(darkTheme = true) { DesignSystemGallery(dark = true, onToggleTheme = {}) }
    }
}
