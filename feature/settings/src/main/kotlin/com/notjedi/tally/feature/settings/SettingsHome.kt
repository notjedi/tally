package com.notjedi.tally.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.data.contacts.PhotoStore
import com.notjedi.tally.core.data.repository.AccountRepository
import com.notjedi.tally.core.data.repository.SettingsRepository
import com.notjedi.tally.core.designsystem.component.GroupLabel
import com.notjedi.tally.core.designsystem.component.LoadingScreen
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.SettingsRow
import com.notjedi.tally.core.designsystem.component.TallyBottomSheet
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.component.TallyCard
import com.notjedi.tally.core.designsystem.component.TallyDivider
import com.notjedi.tally.core.designsystem.component.TallySwitch
import com.notjedi.tally.core.designsystem.component.TallyTextField
import com.notjedi.tally.core.designsystem.component.TallyTopBar
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.AccountId
import com.notjedi.tally.core.model.ledger.AccountWithBalance
import com.notjedi.tally.core.model.period.Period
import com.notjedi.tally.core.model.settings.Settings
import com.notjedi.tally.core.model.settings.ThemeMode
import com.notjedi.tally.core.model.settings.UiPrefs
import com.notjedi.tally.core.ui.AmountText
import com.notjedi.tally.core.ui.LocalAuthenticator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import com.notjedi.tally.core.model.counterparty.AliasKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

data class SettingsUiState(
    val settings: Settings? = null,
    val prefs: UiPrefs = UiPrefs(),
    val accounts: List<AccountWithBalance> = emptyList(),
    val today: LocalDate = LocalDate.MIN,
    /** Your UPI ID, put in reminder pay links. Stored as a UPI alias on "Me". */
    val myUpi: String? = null,
    val upiError: String? = null,
)

/** What the Settings screen can do. Implemented by [SettingsViewModel]; a no-op version drives screenshots. */
interface SettingsActions {
    fun setName(name: String)
    fun setMonthStart(day: Int)
    fun setDefaultAccount(id: AccountId)
    fun setTheme(mode: ThemeMode)
    fun setShowPhotos(show: Boolean)
    fun clearPhotos()
    fun setAppLock(enabled: Boolean)
    fun setUpi(vpa: String)
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    accounts: AccountRepository,
    private val photos: PhotoStore,
    private val people: com.notjedi.tally.core.data.repository.CounterpartyRepository,
    private val clock: Clock,
) : ViewModel(), SettingsActions {
    private val upiError = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val self = repo.settings.flatMapLatest { s -> s.selfCounterpartyId?.let { people.observe(it) } ?: flowOf(null) }

    val state: StateFlow<SettingsUiState> = combine(repo.settings, repo.uiPrefs, accounts.observeAll(), self, upiError) { s, p, a, me, err ->
        SettingsUiState(s, p, a, LocalDate.now(clock), me?.aliases?.firstOrNull { it.kind == AliasKind.UPI }?.displayValue, err)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    override fun setName(name: String) { viewModelScope.launch { repo.setDisplayName(name) } }
    override fun setMonthStart(day: Int) { viewModelScope.launch { repo.setMonthStartDay(day) } }
    override fun setDefaultAccount(id: AccountId) { viewModelScope.launch { repo.setDefaultAccount(id) } }
    override fun setTheme(mode: ThemeMode) { viewModelScope.launch { repo.setTheme(mode) } }
    override fun setShowPhotos(show: Boolean) { viewModelScope.launch { repo.setShowPersonPhotos(show) } }
    override fun clearPhotos() { viewModelScope.launch { photos.clearAll() } }
    override fun setAppLock(enabled: Boolean) { viewModelScope.launch { repo.setAppLock(enabled) } }

    override fun setUpi(vpa: String) {
        viewModelScope.launch {
            val me = repo.current().selfCounterpartyId ?: return@launch
            val old = people.observe(me).first()?.aliases.orEmpty().filter { it.kind == AliasKind.UPI }
            val raw = vpa.trim()
            if (raw.isNotEmpty() && !Regex("^[\\w.\\-]{2,}@[a-zA-Z]{2,}$").matches(raw)) {
                upiError.value = "That doesn't look like a UPI ID (name@bank)"
                return@launch
            }
            old.forEach { people.removeAlias(it.id) }
            upiError.value = when (if (raw.isEmpty()) null else people.addAlias(me, AliasKind.UPI, raw)) {
                is com.notjedi.tally.core.data.repository.AliasResult.BelongsToOther -> "Someone else in Tally already has that UPI ID"
                com.notjedi.tally.core.data.repository.AliasResult.Invalid -> "That doesn't look like a UPI ID (name@bank)"
                else -> null
            }
        }
    }
}

private enum class SettingsSheet { Name, Upi, MonthStart, DefaultAccount }

private val rangeFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val monthName = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    vm: SettingsActions,
    onBack: () -> Unit,
    onCurrency: () -> Unit,
    onAccounts: () -> Unit,
    onCategories: () -> Unit,
    onPeople: () -> Unit,
    onContacts: () -> Unit,
    onGallery: () -> Unit,
) {
    val c = TallyTheme.colors
    val s = state.settings ?: return LoadingScreen()
    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }
    val defaultAccount = state.accounts.firstOrNull { it.account.id == s.defaultAccountId }?.account?.name

    Column(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().padding(horizontal = 20.dp).verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TallyTopBar("Settings", onBack = onBack, large = true)

        GroupLabel("You")
        TallyCard {
            SettingsRow("Name", icon = TallyIcons.Person, value = s.displayName ?: "Not set", onClick = { sheet = SettingsSheet.Name })
            TallyDivider()
            SettingsRow("Your UPI ID", icon = TallyIcons.Link, value = state.myUpi ?: "Not set", subtitle = "For pay links in reminders", onClick = { sheet = SettingsSheet.Upi })
        }

        GroupLabel("Money")
        TallyCard {
            SettingsRow("Base currency", icon = TallyIcons.Wallet, value = s.baseCurrency.code.value, onClick = onCurrency)
            TallyDivider()
            SettingsRow("Month starts on", icon = TallyIcons.Calendar, value = ordinal(s.monthStartDay), onClick = { sheet = SettingsSheet.MonthStart })
            TallyDivider()
            SettingsRow("Default account", icon = TallyIcons.Bank, value = defaultAccount ?: "None", onClick = { sheet = SettingsSheet.DefaultAccount })
            TallyDivider()
            SettingsRow("Accounts", icon = TallyIcons.Card, onClick = onAccounts)
            TallyDivider()
            SettingsRow("Categories", icon = TallyIcons.Tag, onClick = onCategories)
        }

        GroupLabel("People")
        TallyCard {
            SettingsRow("People & shops", icon = TallyIcons.Users, onClick = onPeople)
            TallyDivider()
            SettingsRow("Contacts", icon = TallyIcons.Person, value = if (state.prefs.contactsSyncEnabled) "Syncing" else "Off", onClick = onContacts)
            TallyDivider()
            SettingsRow(
                "Show person photos",
                icon = TallyIcons.Image,
                subtitle = "Off shows initials everywhere",
                trailing = { TallySwitch(state.prefs.showPersonPhotos, vm::setShowPhotos) },
            )
            TallyDivider()
            SettingsRow("Remove cached photos", icon = TallyIcons.Trash, subtitle = "Deletes avatar copies on this phone", onClick = vm::clearPhotos)
        }

        GroupLabel("Privacy")
        TallyCard { AppLockRow(state.prefs.appLock, vm::setAppLock) }

        GroupLabel("Look")
        TallyCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
            SegmentedControl(
                options = listOf("System", "Light", "Dark"),
                selectedIndex = ThemeMode.entries.indexOf(state.prefs.theme),
                onSelect = { vm.setTheme(ThemeMode.entries[it]) },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        GroupLabel("About")
        TallyCard {
            SettingsRow("Design system", icon = TallyIcons.Grid, subtitle = "Tokens and components", onClick = onGallery)
            TallyDivider()
            SettingsRow("Version", icon = TallyIcons.Sparkle, value = "0.1.0 · Phase 1")
        }
    }

    when (sheet) {
        SettingsSheet.Name -> {
            var text by remember { mutableStateOf(s.displayName.orEmpty()) }
            TallyBottomSheet({ sheet = null }, title = "Your name") {
                Text("Shown in the Home greeting. Stays on this phone.", style = TallyTheme.typography.bodySmall, color = c.contentSecondary)
                TallyTextField(text, { text = it }, "Name", placeholder = "Krithic")
                TallyButton("Save", onClick = { vm.setName(text); sheet = null }, icon = TallyIcons.Check, modifier = Modifier.fillMaxWidth())
            }
        }
        SettingsSheet.Upi -> {
            var text by remember { mutableStateOf(state.myUpi.orEmpty()) }
            TallyBottomSheet({ sheet = null }, title = "Your UPI ID") {
                Text(
                    "Reminders you send on WhatsApp include a pay link with this ID and the amount filled in. Stays on this phone.",
                    style = TallyTheme.typography.bodySmall, color = c.contentSecondary,
                )
                TallyTextField(text, { text = it }, "UPI ID", placeholder = "you@okhdfc", isError = state.upiError != null)
                state.upiError?.let { Text(it, style = TallyTheme.typography.captionStrong, color = c.expense) }
                TallyButton("Save", onClick = { vm.setUpi(text); sheet = null }, icon = TallyIcons.Check, modifier = Modifier.fillMaxWidth())
            }
        }
        SettingsSheet.MonthStart -> {
            var day by remember { mutableStateOf(s.monthStartDay) }
            val p = Period.containing(state.today, day)
            TallyBottomSheet({ sheet = null }, title = "Month starts on") {
                Text(
                    "Use your salary day so each month matches a pay cycle. ${p.label.format(monthName)} period: ${p.start.format(rangeFormat)} – ${p.endInclusive.format(rangeFormat)}",
                    style = TallyTheme.typography.bodySmall,
                    color = c.contentSecondary,
                )
                LazyVerticalGrid(GridCells.Fixed(7), Modifier.heightIn(max = 260.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..Period.MAX_START_DAY).toList()) { d ->
                        val on = d == day
                        Text(
                            d.toString(),
                            style = TallyTheme.typography.labelSmall,
                            color = if (on) c.onInverseSurface else c.content,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clip(TallyShapes.ControlInner).background(if (on) c.inverseSurface else c.surface).clickable { day = d }.padding(vertical = 10.dp),
                        )
                    }
                }
                TallyButton("Save", onClick = { vm.setMonthStart(day); sheet = null }, icon = TallyIcons.Check, modifier = Modifier.fillMaxWidth())
            }
        }
        SettingsSheet.DefaultAccount -> TallyBottomSheet({ sheet = null }, title = "Default account") {
            Column {
                state.accounts.forEachIndexed { i, a ->
                    if (i > 0) TallyDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.setDefaultAccount(a.account.id); sheet = null }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(a.account.name, style = TallyTheme.typography.bodyStrong, color = c.content, modifier = Modifier.weight(1f))
                        AmountText(a.balance, TallyTheme.typography.labelSmall, color = c.contentSecondary)
                        if (a.account.id == s.defaultAccountId) Icon(TallyIcons.Check, null, Modifier.padding(start = 8.dp).size(18.dp), tint = c.content)
                    }
                }
            }
        }
        null -> Unit
    }
}

private fun ordinal(n: Int): String {
    val suffix = if (n in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    return "$n$suffix"
}

/**
 * "Lock Tally". Turning it on asks you to unlock once first, so it can't be switched on with a
 * fingerprint or PIN that doesn't work. Turning it off needs no prompt: you're already in.
 */
@Composable
private fun AppLockRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val auth = LocalAuthenticator.current
    val scope = rememberCoroutineScope()
    val available = auth?.canAuthenticate() ?: false
    SettingsRow(
        "Lock Tally",
        icon = TallyIcons.Lock,
        subtitle = when {
            available || enabled -> "Ask for your fingerprint, face or screen lock to open"
            else -> "Set up a fingerprint or screen lock on your phone first"
        },
        trailing = {
            TallySwitch(
                checked = enabled,
                onCheckedChange = { on ->
                    if (!on) onChange(false)
                    else if (auth != null && available) scope.launch {
                        if (auth.authenticate("Turn on app lock", "Confirm it's you")) onChange(true)
                    }
                },
            )
        },
    )
}
