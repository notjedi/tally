package com.notjedi.tally.ui.accounts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.model.AccountType
import com.notjedi.tally.core.model.CurrencyFormatter
import com.notjedi.tally.core.model.Money
import com.notjedi.tally.core.repository.AccountRepository
import com.notjedi.tally.core.settings.SettingsRepository
import com.notjedi.tally.nav.AccountForm
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AccountFormViewModel @Inject constructor(
    private val accountRepo: AccountRepository,
    private val settingsRepo: SettingsRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    val editId: Long = savedStateHandle.toRoute<AccountForm>().id

    private val _state = MutableStateFlow(AccountFormUiState(id = editId))
    val state: StateFlow<AccountFormUiState> = _state.asStateFlow()

    init {
        if (editId != 0L) {
            viewModelScope.launch {
                val account = accountRepo.observe(editId).first() ?: return@launch
                val settings = settingsRepo.settings.first()
                val fmt = CurrencyFormatter(
                    currencyCode = settings.currencyCode,
                    locale = Locale.forLanguageTag(settings.localeTag),
                )
                // Format opening balance back to major units string for editing.
                // Use fractionDigits to compute the divisor without accessing private `factor`.
                val divisor = Math.pow(10.0, fmt.fractionDigits.toDouble())
                val openingMajor = if (account.openingBalanceMinor.minor == 0L) ""
                else "%.${fmt.fractionDigits}f".format(account.openingBalanceMinor.minor.toDouble() / divisor)
                val creditMajor = account.creditLimitMinor?.let {
                    if (it.minor == 0L) ""
                    else "%.${fmt.fractionDigits}f".format(it.minor.toDouble() / divisor)
                } ?: ""

                _state.update { s ->
                    s.copy(
                        id = account.id,
                        name = account.name,
                        type = account.type,
                        openingBalanceText = openingMajor,
                        color = account.color,
                        creditLimitText = creditMajor,
                        statementDay = account.statementDay,
                        dueDay = account.dueDay,
                        last4 = account.last4 ?: "",
                        network = account.network ?: s.network,
                        issuerBank = account.issuerBank ?: "",
                    )
                }
            }
        }
    }

    fun onEvent(event: AccountFormEvent) {
        when (event) {
            is AccountFormEvent.SetName -> _state.update { it.copy(name = event.v, errors = emptyList()) }
            is AccountFormEvent.SetType -> _state.update { it.copy(type = event.v, errors = emptyList()) }
            is AccountFormEvent.SetOpeningBalance -> _state.update { it.copy(openingBalanceText = event.v) }
            is AccountFormEvent.SetColor -> _state.update { it.copy(color = event.v) }
            is AccountFormEvent.SetCreditLimit -> _state.update { it.copy(creditLimitText = event.v) }
            is AccountFormEvent.SetStatementDay -> _state.update { it.copy(statementDay = event.v) }
            is AccountFormEvent.SetDueDay -> _state.update { it.copy(dueDay = event.v) }
            is AccountFormEvent.SetLast4 -> _state.update { it.copy(last4 = event.v) }
            is AccountFormEvent.SetNetwork -> _state.update { it.copy(network = event.v) }
            is AccountFormEvent.SetIssuerBank -> _state.update { it.copy(issuerBank = event.v) }
            AccountFormEvent.Save -> save()
        }
    }

    private fun save() {
        val s = _state.value
        if (s.name.isBlank()) {
            _state.update { it.copy(errors = listOf("Name required")) }
            return
        }

        viewModelScope.launch {
            val settings = settingsRepo.settings.first()
            val fmt = CurrencyFormatter(
                currencyCode = settings.currencyCode,
                locale = Locale.forLanguageTag(settings.localeTag),
            )

            val openingMinor = fmt.parseToMinor(s.openingBalanceText)

            val account = AccountEntity(
                id = s.id,
                name = s.name.trim(),
                type = s.type,
                openingBalanceMinor = Money(openingMinor),
                color = s.color,
                // Credit fields: only set when type is CREDIT_CARD; otherwise null
                creditLimitMinor = if (s.type == AccountType.CREDIT_CARD)
                    Money(fmt.parseToMinor(s.creditLimitText)) else null,
                statementDay = if (s.type == AccountType.CREDIT_CARD) s.statementDay else null,
                dueDay = if (s.type == AccountType.CREDIT_CARD) s.dueDay else null,
                last4 = if (s.type == AccountType.CREDIT_CARD) s.last4.ifBlank { null } else null,
                network = if (s.type == AccountType.CREDIT_CARD) s.network else null,
                issuerBank = if (s.type == AccountType.CREDIT_CARD) s.issuerBank.ifBlank { null } else null,
            )

            accountRepo.upsert(account)
            _state.update { it.copy(saved = true, errors = emptyList()) }
        }
    }

    /** Call from the screen after consuming the saved=true signal to prevent re-navigation. */
    fun onSavedConsumed() {
        _state.update { it.copy(saved = false) }
    }
}
