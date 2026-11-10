package com.notjedi.tally.feature.settings

import com.github.takahirom.roborazzi.captureRoboImage
import com.notjedi.tally.core.data.contacts.SyncResult
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.settings.Settings
import com.notjedi.tally.core.model.settings.ThemeMode
import com.notjedi.tally.core.model.settings.UiPrefs
import com.notjedi.tally.core.testing.SampleData
import com.notjedi.tally.core.ui.TallyPreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.DayOfWeek

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h1400dp-xhdpi")
class SettingsScreenshotTest {
    private object NoActions : SettingsActions {
        override fun setName(name: String) = Unit
        override fun setMonthStart(day: Int) = Unit
        override fun setDefaultAccount(id: AccountId) = Unit
        override fun setTheme(mode: ThemeMode) = Unit
        override fun setShowPhotos(show: Boolean) = Unit
        override fun clearPhotos() = Unit
        override fun setAppLock(enabled: Boolean) = Unit
        override fun setUpi(vpa: String) = Unit
    }

    private val state = SettingsUiState(
        settings = Settings(SampleData.inr, 25, DayOfWeek.MONDAY, SampleData.hdfc.id, null, "Krithic"),
        prefs = UiPrefs(contactsSyncEnabled = true),
        accounts = SampleData.accounts,
        today = SampleData.today,
    )

    @Test
    fun home() = captureRoboImage("src/test/screenshots/settings.png") {
        TallyPreview { SettingsScreen(state, NoActions, {}, {}, {}, {}, {}, {}, {}) }
    }

    @Test
    fun contacts() = captureRoboImage("src/test/screenshots/contacts.png") {
        TallyPreview {
            ContactsSettingsScreen(
                ContactsUiState(
                    prefs = UiPrefs(contactsSyncEnabled = true, contactsLastSyncedAtMillis = 1_795_000_000_000),
                    result = SyncResult(214, 3, 41, 1, listOf("Meera: +91 90000 00001 already belongs to someone else"), imported = 186),
                ),
                {}, {}, {}, {},
            )
        }
    }
}
