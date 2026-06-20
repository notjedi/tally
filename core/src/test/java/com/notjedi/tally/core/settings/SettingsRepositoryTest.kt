package com.notjedi.tally.core.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsRepositoryTest {

    @get:Rule val tmpFolder = TemporaryFolder()

    private fun createRepo(): SettingsRepositoryImpl {
        val testDispatcher = UnconfinedTestDispatcher()
        val testScope = TestScope(testDispatcher)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { tmpFolder.newFile("test_settings.preferences_pb") },
        )
        return SettingsRepositoryImpl(dataStore)
    }

    @Test fun freshSettingsEmitDefaults() = runTest {
        val repo = createRepo()
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.currencyCode).isEqualTo("INR")
            assertThat(s.localeTag).isEqualTo("en-IN")
            assertThat(s.themeMode).isEqualTo("SYSTEM")
            assertThat(s.useDynamic).isTrue()
            assertThat(s.presetId).isEqualTo("grape")
            assertThat(s.customSeedArgb).isNull()
            assertThat(s.amoled).isFalse()
            assertThat(s.contrast).isEqualTo("STANDARD")
            assertThat(s.paletteStyle).isEqualTo("VIBRANT")
            assertThat(s.animations).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setCurrencyUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setCurrency("USD")
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.currencyCode).isEqualTo("USD")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setLocalUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setLocale("en-US")
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.localeTag).isEqualTo("en-US")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setThemeModeUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setThemeMode("DARK")
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.themeMode).isEqualTo("DARK")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setUseDynamicUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setUseDynamic(false)
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.useDynamic).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setPresetUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setPreset("ocean")
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.presetId).isEqualTo("ocean")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setCustomSeedUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setCustomSeed(0xFF123456.toInt())
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.customSeedArgb).isEqualTo(0xFF123456.toInt())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setCustomSeedNullClearsSettings() = runTest {
        val repo = createRepo()
        repo.setCustomSeed(0xFF123456.toInt())
        repo.setCustomSeed(null)
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.customSeedArgb).isNull()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setAmoledUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setAmoled(true)
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.amoled).isTrue()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setContrastUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setContrast("HIGH")
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.contrast).isEqualTo("HIGH")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setPaletteStyleUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setPaletteStyle("TONAL_SPOT")
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.paletteStyle).isEqualTo("TONAL_SPOT")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test fun setAnimationsUpdatesSettings() = runTest {
        val repo = createRepo()
        repo.setAnimations(false)
        repo.settings.test {
            val s = awaitItem()
            assertThat(s.animations).isFalse()
            cancelAndIgnoreRemainingEvents()
        }
    }
}
