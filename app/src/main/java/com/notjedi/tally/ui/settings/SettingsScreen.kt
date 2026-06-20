package com.notjedi.tally.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.design.components.ThemePicker
import com.notjedi.tally.design.theme.ThemeOptions

// ────────────────────────────────────────────────────────────────
// Data
// ────────────────────────────────────────────────────────────────

private data class CurrencyEntry(val code: String, val symbol: String, val label: String)

private val currencies = listOf(
    CurrencyEntry("INR", "₹", "INR ₹"),
    CurrencyEntry("USD", "$", "USD \$"),
    CurrencyEntry("EUR", "€", "EUR €"),
    CurrencyEntry("GBP", "£", "GBP £"),
    CurrencyEntry("JPY", "¥", "JPY ¥"),
)

private data class LocaleEntry(val tag: String, val label: String)

private val locales = listOf(
    LocaleEntry("en-IN", "English (India)"),
    LocaleEntry("en-US", "English (US)"),
    LocaleEntry("en-GB", "English (UK)"),
    LocaleEntry("hi-IN", "Hindi (India)"),
    LocaleEntry("de-DE", "German (Germany)"),
    LocaleEntry("fr-FR", "French (France)"),
    LocaleEntry("ja-JP", "Japanese (Japan)"),
    LocaleEntry("zh-CN", "Chinese (Simplified)"),
    LocaleEntry("es-ES", "Spanish (Spain)"),
    LocaleEntry("pt-BR", "Portuguese (Brazil)"),
)

// ────────────────────────────────────────────────────────────────
// Route
// ────────────────────────────────────────────────────────────────

@Composable
fun SettingsRoute(
    onClose: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        onThemeChange = viewModel::onThemeChange,
        onCurrencyChange = viewModel::onCurrencyChange,
        onLocaleChange = viewModel::onLocaleChange,
        onAnimationsChange = viewModel::onAnimationsChange,
        onUseGroupingSeparatorChange = viewModel::onUseGroupingSeparatorChange,
        onClose = onClose,
    )
}

// ────────────────────────────────────────────────────────────────
// Screen
// ────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onThemeChange: (ThemeOptions) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onLocaleChange: (String) -> Unit = {},
    onAnimationsChange: (Boolean) -> Unit = {},
    onUseGroupingSeparatorChange: (Boolean) -> Unit = {},
    onClose: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            // ── Appearance ──────────────────────────────────────
            SectionHeader("Appearance")

            ThemePicker(
                options = state.themeOptions,
                dynamicSupported = state.dynamicSupported,
                onChange = onThemeChange,
                modifier = Modifier.fillMaxWidth(),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // ── Currency ────────────────────────────────────────
            SectionHeader("Currency")

            CurrencyDropdown(
                currencyCode = state.currencyCode,
                onSelect = onCurrencyChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // ── Language / Locale ────────────────────────────────
            SectionHeader("Language")

            LocaleDropdown(
                localeTag = state.localeTag,
                onSelect = onLocaleChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            // ── Display / Number format ──────────────────────────
            SectionHeader("Display")

            SwitchRow(
                label = "Animations & haptics",
                checked = state.animations,
                onCheckedChange = onAnimationsChange,
                contentDescription = "Animations and haptics",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            SwitchRow(
                label = "Thousands separator",
                checked = state.useGroupingSeparator,
                onCheckedChange = onUseGroupingSeparatorChange,
                contentDescription = "Thousands separator in amounts",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

// ────────────────────────────────────────────────────────────────
// Internal helpers
// ────────────────────────────────────────────────────────────────

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { this.contentDescription = contentDescription },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencyDropdown(
    currencyCode: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = currencies.firstOrNull { it.code == currencyCode } ?: currencies.first()

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Currency") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            currencies.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.label) },
                    onClick = {
                        onSelect(entry.code)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocaleDropdown(
    localeTag: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = locales.firstOrNull { it.tag == localeTag } ?: locales.first()

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Language / region") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            locales.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.label) },
                    onClick = {
                        onSelect(entry.tag)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}
