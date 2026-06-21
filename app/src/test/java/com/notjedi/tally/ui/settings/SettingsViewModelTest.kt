package com.notjedi.tally.ui.settings

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.notjedi.tally.core.settings.Settings
import com.notjedi.tally.core.settings.SettingsRepository
import com.notjedi.tally.design.theme.Contrast
import com.notjedi.tally.design.theme.ThemeMode
import com.notjedi.tally.design.theme.ThemeOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val settingsFlow = MutableStateFlow(Settings())

    /** Fake repo that actually applies mutations so re-emissions reflect changes. */
    private val fakeRepo = object : SettingsRepository {
        override val settings: Flow<Settings> = settingsFlow
        override suspend fun setCurrency(code: String) {
            settingsFlow.update { it.copy(currencyCode = code) }
        }
        override suspend fun setLocale(tag: String) {
            settingsFlow.update { it.copy(localeTag = tag) }
        }
        override suspend fun setThemeMode(mode: String) {
            settingsFlow.update { it.copy(themeMode = mode) }
        }
        override suspend fun setUseDynamic(value: Boolean) {
            settingsFlow.update { it.copy(useDynamic = value) }
        }
        override suspend fun setPreset(id: String) {
            settingsFlow.update { it.copy(presetId = id) }
        }
        override suspend fun setCustomSeed(argb: Int?) {
            settingsFlow.update { it.copy(customSeedArgb = argb) }
        }
        override suspend fun setAmoled(value: Boolean) {
            settingsFlow.update { it.copy(amoled = value) }
        }
        override suspend fun setContrast(value: String) {
            settingsFlow.update { it.copy(contrast = value) }
        }
        override suspend fun setPaletteStyle(value: String) {
            settingsFlow.update { it.copy(paletteStyle = value) }
        }
        override suspend fun setAnimations(value: Boolean) {
            settingsFlow.update { it.copy(animations = value) }
        }
        override suspend fun setUseGroupingSeparator(value: Boolean) {
            settingsFlow.update { it.copy(useGroupingSeparator = value) }
        }
        override suspend fun setCategorySeedVersion(value: Int) {
            settingsFlow.update { it.copy(categorySeedVersion = value) }
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    private fun makeVm() = SettingsViewModel(fakeRepo)

    @Test
    fun `uiState exposes ThemeOptions and currencyCode from settings`() = runTest {
        val vm = makeVm()
        vm.uiState.test {
            val s = awaitItem()
            assertThat(s.themeOptions.mode).isEqualTo(ThemeMode.SYSTEM)
            assertThat(s.currencyCode).isEqualTo("INR")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onThemeChange persists mode change and re-emits`() = runTest {
        val vm = makeVm()
        vm.uiState.test {
            val initial = awaitItem()
            val darkOptions = initial.themeOptions.copy(mode = ThemeMode.DARK)
            vm.onThemeChange(darkOptions)
            val updated = awaitItem()
            assertThat(updated.themeOptions.mode).isEqualTo(ThemeMode.DARK)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onThemeChange persists contrast change`() = runTest {
        val vm = makeVm()
        vm.uiState.test {
            val initial = awaitItem()
            val highContrastOptions = initial.themeOptions.copy(contrast = Contrast.HIGH)
            vm.onThemeChange(highContrastOptions)
            val updated = awaitItem()
            assertThat(updated.themeOptions.contrast).isEqualTo(Contrast.HIGH)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `onCurrencyChange persists and re-emits`() = runTest {
        val vm = makeVm()
        vm.uiState.test {
            awaitItem() // initial
            vm.onCurrencyChange("USD")
            val updated = awaitItem()
            assertThat(updated.currencyCode).isEqualTo("USD")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `uiState updates when settings flow changes externally`() = runTest {
        val vm = makeVm()
        vm.uiState.test {
            awaitItem()
            settingsFlow.value = Settings(currencyCode = "EUR", themeMode = "LIGHT")
            val updated = awaitItem()
            assertThat(updated.currencyCode).isEqualTo("EUR")
            assertThat(updated.themeOptions.mode).isEqualTo(ThemeMode.LIGHT)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
