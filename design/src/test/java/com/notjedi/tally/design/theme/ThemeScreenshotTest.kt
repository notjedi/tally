package com.notjedi.tally.design.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ThemeScreenshotTest {

    @get:Rule val compose = createComposeRule()

    /** A swatch composable that renders M3 color roles as labeled color boxes. */
    @Composable
    private fun ThemeSwatch(label: String) {
        val cs = MaterialTheme.colorScheme
        Column(
            modifier = Modifier
                .background(cs.background)
                .padding(16.dp)
                .width(360.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineLarge,
                color = cs.onBackground,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "Primary"   to cs.primary,
                    "Secondary" to cs.secondary,
                    "Tertiary"  to cs.tertiary,
                    "Error"     to cs.error,
                    "Surface"   to cs.surface,
                ).forEach { (name, color) ->
                    ColorChip(name = name, color = color, textColor = cs.onBackground)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "Background" to cs.background,
                    "SurfaceVar" to cs.surfaceVariant,
                    "Outline"    to cs.outline,
                ).forEach { (name, color) ->
                    ColorChip(name = name, color = color, textColor = cs.onBackground)
                }
            }
        }
    }

    @Composable
    private fun ColorChip(name: String, color: Color, textColor: Color) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(color, MaterialTheme.shapes.small),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = name,
                fontSize = 8.sp,
                color = textColor,
                maxLines = 1,
            )
        }
    }

    private fun swatch(options: ThemeOptions, label: String) {
        compose.setContent {
            TallyTheme(options) {
                Surface { ThemeSwatch(label = label) }
            }
        }
    }

    @Test fun grapeLight() {
        swatch(
            options = ThemeOptions(presetId = "grape", mode = ThemeMode.LIGHT, useDynamic = false),
            label = "Grape — Light",
        )
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/grape-light.png",
        )
    }

    @Test fun grapeDark() {
        swatch(
            options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, useDynamic = false),
            label = "Grape — Dark",
        )
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/grape-dark.png",
        )
    }

    @Test fun grapeDarkAmoled() {
        swatch(
            options = ThemeOptions(presetId = "grape", mode = ThemeMode.DARK, amoled = true, useDynamic = false),
            label = "Grape — Dark AMOLED",
        )
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/grape-dark-amoled.png",
        )
    }

    @Test fun gruvboxDark() {
        swatch(
            options = ThemeOptions(presetId = "gruvbox", mode = ThemeMode.DARK, useDynamic = false),
            label = "Gruvbox — Dark",
        )
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/gruvbox-dark.png",
        )
    }

    @Test fun catppuccinMocha() {
        swatch(
            options = ThemeOptions(presetId = "catppuccin", mode = ThemeMode.DARK, useDynamic = false),
            label = "Catppuccin Mocha",
        )
        compose.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/catppuccin-mocha.png",
        )
    }
}
