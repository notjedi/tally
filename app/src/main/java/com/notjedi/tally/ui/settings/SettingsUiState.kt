package com.notjedi.tally.ui.settings

import androidx.compose.runtime.Immutable
import com.notjedi.tally.design.theme.ThemeOptions

@Immutable
data class SettingsUiState(
    val themeOptions: ThemeOptions = ThemeOptions(),
    val currencyCode: String = "INR",
    val dynamicSupported: Boolean = false,
    val localeTag: String = "en-IN",
    val animations: Boolean = true,
    val useGroupingSeparator: Boolean = true,
)
