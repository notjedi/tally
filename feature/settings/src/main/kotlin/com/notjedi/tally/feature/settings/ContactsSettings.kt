package com.notjedi.tally.feature.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.notjedi.tally.core.contacts.ContactsSyncScheduler
import com.notjedi.tally.core.data.contacts.ContactsSource
import com.notjedi.tally.core.data.contacts.SyncContacts
import com.notjedi.tally.core.data.contacts.SyncResult
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.designsystem.component.SettingsRow
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallySwitch
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.settings.UiPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class ContactsUiState(
    val prefs: UiPrefs = UiPrefs(),
    val syncing: Boolean = false,
    val result: SyncResult? = null,
    val permissionDenied: Boolean = false,
)

@HiltViewModel
class ContactsSettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val source: ContactsSource,
    private val sync: SyncContacts,
    private val scheduler: ContactsSyncScheduler,
) : ViewModel() {
    private val syncing = MutableStateFlow(false)
    private val result = MutableStateFlow<SyncResult?>(null)
    private val denied = MutableStateFlow(false)

    val state: StateFlow<ContactsUiState> = combine(settings.uiPrefs, syncing, result, denied) { p, s, r, d ->
        ContactsUiState(p, s, r, d)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContactsUiState())

    val hasPermission get() = source.hasPermission()

    /** Called after the permission dialog (or directly when already granted). */
    fun enable(granted: Boolean) = viewModelScope.launch {
        denied.value = !granted
        if (!granted) return@launch
        settings.setContactsSyncEnabled(true)
        if (state.value.prefs.contactsWeeklySync) scheduler.scheduleWeekly()
        syncNow()
    }

    fun disable() = viewModelScope.launch {
        settings.setContactsSyncEnabled(false)
        scheduler.cancelWeekly()
    }

    fun setWeekly(on: Boolean) = viewModelScope.launch {
        settings.setContactsWeeklySync(on)
        if (on && state.value.prefs.contactsSyncEnabled) scheduler.scheduleWeekly() else scheduler.cancelWeekly()
    }

    fun syncNow() = viewModelScope.launch {
        syncing.value = true
        result.value = sync()
        syncing.value = false
    }
}

@Serializable
data object ContactsSettingsRoute

private val syncedFormat = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH)

fun NavGraphBuilder.contactsSettingsScreen(onBack: () -> Unit) {
    composable<ContactsSettingsRoute> {
        val vm: ContactsSettingsViewModel = hiltViewModel()
        val state by vm.state.collectAsStateWithLifecycle()
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.enable(it) }
        ContactsSettingsScreen(
            state = state,
            onBack = onBack,
            onToggle = { on ->
                when {
                    !on -> vm.disable()
                    vm.hasPermission -> vm.enable(true)
                    else -> permission.launch(Manifest.permission.READ_CONTACTS)
                }
            },
            onWeekly = vm::setWeekly,
            onSyncNow = { vm.syncNow() },
        )
    }
}

@Composable
fun ContactsSettingsScreen(
    state: ContactsUiState,
    onBack: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onWeekly: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val p = state.prefs
    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TallyTopBar("Contacts", onBack = onBack)
        Text(
            "Sync adds everyone in your contacts who has a phone number as a person, and keeps their " +
                "names, numbers and photos up to date. Names or photos you change in Tally are never overwritten. " +
                "Everything stays on this phone.",
            style = t.bodySmall,
            color = c.contentSecondary,
        )
        TallyCard {
            SettingsRow("Sync contacts", icon = TallyIcons.Repeat, trailing = { TallySwitch(p.contactsSyncEnabled, onToggle) })
            if (p.contactsSyncEnabled) {
                TallyDivider()
                SettingsRow("Every week", icon = TallyIcons.Calendar, subtitle = "Runs in the background", trailing = { TallySwitch(p.contactsWeeklySync, onWeekly) })
                TallyDivider()
                SettingsRow(
                    "Last synced",
                    icon = TallyIcons.Clock,
                    value = p.contactsLastSyncedAtMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(syncedFormat) } ?: "Never",
                )
            }
        }
        if (state.permissionDenied) {
            Text("Contacts permission was denied. You can still pick contacts one at a time when adding a payee.", style = t.captionStrong, color = c.warningStrong)
        }
        if (p.contactsSyncEnabled) {
            TallyButton(if (state.syncing) "Syncing…" else "Sync now", onSyncNow, icon = TallyIcons.Repeat, modifier = Modifier.fillMaxWidth())
        }
        state.result?.let { r ->
            TallyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                Text(
                    listOfNotNull(
                        "${r.imported} added",
                        "${r.updated} updated",
                        "${r.newPhotos} new photos",
                        if (r.unlinked > 0) "${r.unlinked} unlinked" else null,
                    ).joinToString(" · "),
                    style = t.bodyStrong,
                    color = c.content,
                )
                Text("${r.checked} contacts with a phone number", style = t.caption, color = c.contentTertiary)
                r.conflicts.forEach { Text(it, style = t.caption, color = c.warningStrong, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
    }
}
