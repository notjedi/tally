package com.notjedi.tally.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.notjedi.tally.design.theme.Contrast
import com.notjedi.tally.design.theme.Presets
import com.notjedi.tally.design.theme.ThemeMode
import com.notjedi.tally.design.theme.ThemeOptions
import com.notjedi.tally.design.theme.resolveColorScheme

/**
 * The three palette styles surfaced in the UI.
 * Mono preset ignores this setting (always Monochrome — enforced by [specFor]).
 */
enum class PaletteStyleOption(val label: String, val style: PaletteStyle) {
    VIBRANT("Vibrant", PaletteStyle.Vibrant),
    TONAL("Tonal Spot", PaletteStyle.TonalSpot),
    EXPRESSIVE("Expressive", PaletteStyle.Expressive);

    companion object {
        fun from(s: PaletteStyle): PaletteStyleOption =
            entries.firstOrNull { it.style == s } ?: VIBRANT
    }
}

/**
 * A fully stateless settings panel for theme configuration.
 *
 * All changes are emitted via [onChange] as a new [ThemeOptions] copy — caller holds state.
 *
 * Sections:
 * - Mode: Light / Dark / System (SegmentedSelector)
 * - Dynamic color switch (shown only when [dynamicSupported])
 * - Preset swatches (color circles)
 * - AMOLED switch
 * - Contrast: Standard / Medium / High (SegmentedSelector)
 * - Palette style: Vibrant / Tonal Spot / Expressive (SegmentedSelector)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePicker(
    options: ThemeOptions,
    dynamicSupported: Boolean,
    onChange: (ThemeOptions) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Mode selector
        Text("Mode", style = MaterialTheme.typography.labelLarge)
        SegmentedSelector(
            options = listOf("Light", "Dark", "System"),
            selectedIndex = when (options.mode) {
                ThemeMode.LIGHT  -> 0
                ThemeMode.DARK   -> 1
                ThemeMode.SYSTEM -> 2
            },
            onSelect = { index ->
                onChange(
                    options.copy(
                        mode = when (index) {
                            0    -> ThemeMode.LIGHT
                            1    -> ThemeMode.DARK
                            else -> ThemeMode.SYSTEM
                        },
                    ),
                )
            },
        )

        // Dynamic color (shown only on supported devices)
        if (dynamicSupported) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Dynamic color",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = options.useDynamic,
                    onCheckedChange = { onChange(options.copy(useDynamic = it)) },
                    modifier = Modifier.semantics { contentDescription = "Dynamic color" },
                )
            }
        }

        // Preset swatches
        Text("Color theme", style = MaterialTheme.typography.labelLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Presets.all.forEach { preset ->
                val swatchColor = when (val spec = preset.spec) {
                    is com.notjedi.tally.design.theme.ThemeSpec.Seed ->
                        resolveColorScheme(spec, dark = false, amoled = false, Contrast.STANDARD).primary
                    is com.notjedi.tally.design.theme.ThemeSpec.Explicit ->
                        spec.light.primary
                }
                val isSelected = options.presetId == preset.id
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(color = swatchColor, shape = CircleShape)
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 3.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape,
                                )
                            } else Modifier,
                        )
                        .clickable {
                            onChange(
                                options.copy(
                                    presetId = preset.id,
                                    customSeedArgb = null,
                                ),
                            )
                        }
                        .semantics {
                            contentDescription = "Select ${preset.label} preset"
                        },
                )
            }
        }

        // AMOLED switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "AMOLED black",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = options.amoled,
                onCheckedChange = { onChange(options.copy(amoled = it)) },
                modifier = Modifier.semantics { contentDescription = "AMOLED black" },
            )
        }

        // Contrast selector
        Text("Contrast", style = MaterialTheme.typography.labelLarge)
        SegmentedSelector(
            options = listOf("Standard", "Medium", "High"),
            selectedIndex = when (options.contrast) {
                Contrast.STANDARD -> 0
                Contrast.MEDIUM   -> 1
                Contrast.HIGH     -> 2
            },
            onSelect = { index ->
                onChange(
                    options.copy(
                        contrast = when (index) {
                            0    -> Contrast.STANDARD
                            1    -> Contrast.MEDIUM
                            else -> Contrast.HIGH
                        },
                    ),
                )
            },
        )

        // Palette style selector
        Text("Palette style", style = MaterialTheme.typography.labelLarge)
        val currentStyleOption = PaletteStyleOption.from(options.paletteStyle)
        SegmentedSelector(
            options = PaletteStyleOption.entries.map { it.label },
            selectedIndex = PaletteStyleOption.entries.indexOf(currentStyleOption),
            onSelect = { index ->
                onChange(options.copy(paletteStyle = PaletteStyleOption.entries[index].style))
            },
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}
