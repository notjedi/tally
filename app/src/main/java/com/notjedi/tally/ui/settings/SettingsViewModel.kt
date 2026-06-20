package com.notjedi.tally.ui.settings

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.settings.SettingsRepository
import com.notjedi.tally.design.theme.ThemeOptions
import com.notjedi.tally.theme.toSettings
import com.notjedi.tally.theme.toThemeOptions
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = repo.settings
        .map { s ->
            SettingsUiState(
                themeOptions = s.toThemeOptions(),
                currencyCode = s.currencyCode,
                dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                localeTag = s.localeTag,
                animations = s.animations,
                useGroupingSeparator = s.useGroupingSeparator,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onThemeChange(options: ThemeOptions) = viewModelScope.launch {
        val base = repo.settings.first()
        val s = options.toSettings(base)
        repo.setThemeMode(s.themeMode)
        repo.setUseDynamic(s.useDynamic)
        repo.setPreset(s.presetId)
        repo.setCustomSeed(s.customSeedArgb)
        repo.setAmoled(s.amoled)
        repo.setContrast(s.contrast)
        repo.setPaletteStyle(s.paletteStyle)
    }

    fun onCurrencyChange(code: String) = viewModelScope.launch {
        repo.setCurrency(code)
    }

    fun onLocaleChange(tag: String) = viewModelScope.launch {
        repo.setLocale(tag)
    }

    fun onAnimationsChange(enabled: Boolean) = viewModelScope.launch {
        repo.setAnimations(enabled)
    }

    fun onUseGroupingSeparatorChange(enabled: Boolean) = viewModelScope.launch {
        repo.setUseGroupingSeparator(enabled)
    }
}
