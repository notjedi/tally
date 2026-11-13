package com.notjedi.tally.feature.transaction

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.component.AmountCaret
import com.notjedi.tally.core.designsystem.component.KeypadKey
import com.notjedi.tally.core.designsystem.component.SegmentedControl
import com.notjedi.tally.core.designsystem.component.SegmentedStyle
import com.notjedi.tally.core.designsystem.component.TallyIconButton
import com.notjedi.tally.core.designsystem.component.TallyKeypad
import com.notjedi.tally.core.designsystem.component.TallySwitch
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.containerTransform
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.TransactionType
import com.notjedi.tally.core.model.money.AmountResult
import com.notjedi.tally.core.model.money.ExpressionKey
import com.notjedi.tally.core.model.money.Operator
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.accountIcon
import com.notjedi.tally.core.ui.categoryIcon
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private enum class Sheet { Category, Account, ToAccount, Counterparty, Date }

private val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTxnScreen(
    state: AddTxnUiState,
    onAction: (AddTxnAction) -> Unit,
    onClose: () -> Unit,
    onPickContact: () -> Unit = {},
    sharedKey: String? = null,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    var sheet by remember { mutableStateOf<Sheet?>(null) }
    val focus = LocalFocusManager.current
    // The note's place on screen, for telling taps on it from taps elsewhere.
    var note by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var screen by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Column(
        Modifier
            .then(if (sharedKey != null) Modifier.containerTransform(sharedKey, TallyShapes.Card, openOnly = true) else Modifier)
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            // A touch anywhere but the note (the amount, a field, the keypad) leaves the note and
            // closes the keyboard. Watches touches without taking them, so the tap still works.
            .onGloballyPositioned { screen = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val n = note
                    val s = screen
                    val onNote = n != null && s != null && n.isAttached && s.isAttached && s.localBoundingBoxOf(n).contains(down.position)
                    if (!onNote) focus.clearFocus()
                }
            },
    ) {
        // Top bar
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TallyIconButton(TallyIcons.Close, "Close", onClose)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                SegmentedControl(
                    options = listOf("Expense", "Income", "Transfer"),
                    selectedIndex = types.indexOf(state.type),
                    onSelect = { onAction(AddTxnAction.SetType(types[it])) },
                    style = SegmentedStyle.Inverse,
                    fill = false,
                )
            }
            Spacer(Modifier.width(44.dp))
        }

        // Note. The hint shows only while the field is empty and not being typed in. Closing the
        // keyboard (Back) also leaves the field, so the hint comes back.
        var noteFocused by remember { mutableStateOf(false) }

        // Amount. Its caret hides while you type a note, so there's only one cursor on screen.
        AmountDisplay(state, caretVisible = !noteFocused)

        val imeVisible = WindowInsets.isImeVisible
        LaunchedEffect(imeVisible) { if (!imeVisible) focus.clearFocus() }
        BasicTextField(
            value = state.note,
            onValueChange = { onAction(AddTxnAction.SetNote(it)) },
            singleLine = true,
            textStyle = t.bodySmall.copy(color = c.contentSecondary, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(c.content),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                .onFocusChanged { noteFocused = it.isFocused }
                .onGloballyPositioned { note = it },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.Center) {
                    if (state.note.isEmpty() && !noteFocused) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(TallyIcons.Edit, null, Modifier.size(14.dp), tint = c.contentTertiary)
                            Text("Add a note", style = t.bodySmall, color = c.contentTertiary)
                        }
                    }
                    inner()
                }
            },
        )

        Spacer(Modifier.height(10.dp))

        // Chips
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            if (state.type == TransactionType.TRANSFER) {
                ChoiceChip(state.account?.account?.name ?: "From", state.account?.let { accountIcon(it.account.type) } ?: TallyIcons.Bank, state.account != null) { sheet = Sheet.Account }
                Box(Modifier.size(38.dp).clip(CircleShape).clickable { onAction(AddTxnAction.SwapAccounts) }, contentAlignment = Alignment.Center) {
                    Icon(TallyIcons.Transfer, "Swap accounts", Modifier.size(18.dp), tint = c.contentSecondary)
                }
                ChoiceChip(state.toAccount?.account?.name ?: "To", state.toAccount?.let { accountIcon(it.account.type) } ?: TallyIcons.Bank, state.toAccount != null) { sheet = Sheet.ToAccount }
            } else {
                ChoiceChip(categoryLabel(state.category, state.categories) ?: "Category", state.category?.let { categoryIcon(it.icon) } ?: TallyIcons.Tag, state.category != null) { sheet = Sheet.Category }
                ChoiceChip(state.account?.account?.name ?: "Account", state.account?.let { accountIcon(it.account.type) } ?: TallyIcons.Bank, state.account != null) { sheet = Sheet.Account }
            }
            ChoiceChip(dateLabel(state.date), TallyIcons.Calendar, true) { sheet = Sheet.Date }
        }

        // Paid to / received from
        if (state.type != TransactionType.TRANSFER) {
            Spacer(Modifier.height(12.dp))
            CounterpartyField(state) { sheet = Sheet.Counterparty }
        }

        if (state.type == TransactionType.EXPENSE && !state.editing) {
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(TallyShapes.Card).background(c.splitContainer).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.notjedi.tally.core.designsystem.component.IconTile(TallyIcons.Split, c.split, c.onInverseSurface.takeIf { !c.isDark } ?: c.background, size = 38.dp, iconSize = 18.dp)
                Column(Modifier.weight(1f)) {
                    Text("Split this", style = t.label, color = c.splitInk)
                    Text("Pick people and how to divide it next", style = t.caption, color = c.splitStrong)
                }
                TallySwitch(state.splitAfterSave, { onAction(AddTxnAction.SetSplit(it)) }, checkedColor = c.splitStrong)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Exclude from reports", style = t.bodyStrong, color = c.content)
                Text("Won't count toward spend or income", style = t.caption, color = c.contentTertiary)
            }
            TallySwitch(state.excludeFromReports, { onAction(AddTxnAction.SetExclude(it)) })
        }

        Spacer(Modifier.weight(1f))

        // Errors
        val errorText = state.errors.firstOrNull()?.message() ?: (state.result as? AmountResult.Invalid)?.let {
            when (it.reason) {
                AmountResult.Reason.NotPositive -> "Amount must be more than zero"
                AmountResult.Reason.TooLarge -> "That amount looks too large"
                AmountResult.Reason.Incomplete -> null
            }
        }
        if (errorText != null) {
            Text(errorText, style = t.captionStrong, color = c.expense, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), textAlign = TextAlign.Center)
        }

        TallyKeypad(
            onKey = { key ->
                when (key) {
                    is KeypadKey.Digit -> onAction(AddTxnAction.Key(if (key.value == '.') ExpressionKey.Dot else ExpressionKey.Digit(key.value - '0')))
                    is KeypadKey.Operator -> onAction(
                        AddTxnAction.Key(
                            ExpressionKey.Op(
                                when (key.symbol) {
                                    '+' -> Operator.Plus
                                    '−' -> Operator.Minus
                                    else -> Operator.Times
                                },
                            ),
                        ),
                    )
                    KeypadKey.Delete -> onAction(AddTxnAction.Key(ExpressionKey.Backspace))
                    KeypadKey.Done -> onAction(AddTxnAction.Save)
                }
            },
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }

    when (sheet) {
        Sheet.Category -> CategoryPickerSheet(
            state.categories, state.category?.id, { onAction(AddTxnAction.PickCategory(it)); sheet = null }, { sheet = null },
            onCreateSub = { parent, name -> onAction(AddTxnAction.CreateSubCategory(parent, name)); sheet = null },
            onSelect = { onAction(AddTxnAction.PickCategory(it)) },
        )
        Sheet.Account -> AccountPickerSheet("From account".takeIf { state.type == TransactionType.TRANSFER } ?: "Account", state.accounts, state.account?.account?.id, { onAction(AddTxnAction.PickAccount(it)); sheet = null }, { sheet = null })
        Sheet.ToAccount -> AccountPickerSheet("To account", state.accounts, state.toAccount?.account?.id, { onAction(AddTxnAction.PickToAccount(it)); sheet = null }, { sheet = null })
        Sheet.Counterparty -> CounterpartyPickerSheet(
            title = if (state.type == TransactionType.INCOME) "Received from" else "Paid to",
            query = state.counterpartyQuery,
            results = state.counterpartyResults,
            catalog = state.catalogResults,
            onPickCatalog = { onAction(AddTxnAction.PickCatalogMerchant(it)); sheet = null },
            selected = state.counterparty?.id,
            onQuery = { onAction(AddTxnAction.CounterpartyQuery(it)) },
            onPick = { onAction(AddTxnAction.PickCounterparty(it)); sheet = null },
            onCreate = { name, kind -> onAction(AddTxnAction.CreateCounterparty(name, kind)); sheet = null },
            onPickContact = { sheet = null; onPickContact() },
            onDismiss = { sheet = null },
        )
        Sheet.Date -> DatePickerSheet(state.date, state.time, { d, tm -> onAction(AddTxnAction.SetDate(d)); onAction(AddTxnAction.SetTime(tm)); sheet = null }, { sheet = null })
        null -> Unit
    }
}

@Composable
private fun AmountDisplay(state: AddTxnUiState, caretVisible: Boolean = true) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val shown = groupExpression(state.expression.ifEmpty { "0" }, indian = state.currency.code.value == "INR")

    // Refused key or Save: reject buzz and a short side-to-side shake of the amount.
    val shake = remember { Animatable(0f) }
    LaunchedEffect(state.rejects) {
        if (state.rejects == 0) return@LaunchedEffect
        haptic.performHapticFeedback(HapticFeedbackType.Reject)
        shake.snapTo(0f)
        shake.animateTo(1f, tween(320, easing = LinearEasing))
        shake.snapTo(0f)
    }
    LaunchedEffect(state.savedId) {
        if (state.savedId != null) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
    }
    val shakePx = with(density) { 10.dp.toPx() }

    Column(
        Modifier.fillMaxWidth().padding(top = 18.dp).graphicsLayer {
            val p = shake.value
            translationX = sin(p * 4 * PI).toFloat() * shakePx * (1 - p)
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fmt.symbol(state.currency.code.value), style = t.amountLarge, color = c.contentTertiary)
            Text(
                shown,
                style = if (shown.length > 9) t.amountLarge else t.amountEntry,
                color = if (state.expression.isEmpty()) c.contentTertiary else c.content,
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            AmountCaret(visible = caretVisible, restartKey = state.expression)
        }
        val live = (state.result as? AmountResult.Valid)?.money
        val hasOp = state.expression.any { it == '+' || it == '−' || it == '×' }
        Text(
            if (hasOp && live != null) "= ${fmt.format(live)}" else " ",
            style = t.captionStrong,
            color = c.contentSecondary,
        )
    }
}

@Composable
private fun ChoiceChip(label: String, icon: ImageVector, chosen: Boolean, onClick: () -> Unit) {
    val c = TallyTheme.colors
    Row(
        Modifier
            .clip(CircleShape)
            .background(c.surface)
            .border(1.dp, if (chosen) c.border else c.contentTertiary.copy(alpha = 0.6f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(15.dp), tint = if (chosen) c.content else c.contentTertiary)
        Text(label, style = TallyTheme.typography.captionStrong.copy(fontSize = TallyTheme.typography.labelSmall.fontSize), color = if (chosen) c.content else c.contentTertiary, maxLines = 1)
    }
}

@Composable
private fun CounterpartyField(state: AddTxnUiState, onClick: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val cp = state.counterparty
    Row(
        Modifier
            .fillMaxWidth()
            .clip(TallyShapes.Field)
            .background(c.surface)
            .border(1.dp, c.border, TallyShapes.Field)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (cp != null) {
            CounterpartyAvatar(cp, size = 34.dp)
        } else {
            Icon(TallyIcons.Person, null, Modifier.size(20.dp), tint = c.contentTertiary)
        }
        Column(Modifier.weight(1f)) {
            Text(if (state.type == TransactionType.INCOME) "Received from" else "Paid to", style = t.caption, color = c.contentTertiary)
            Text(cp?.name ?: "Optional — a person or a shop", style = t.bodyStrong, color = if (cp != null) c.content else c.contentTertiary, maxLines = 1)
        }
        Icon(TallyIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.contentTertiary)
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

private fun dateLabel(date: LocalDate): String {
    val today = LocalDate.now()
    return when (date) {
        LocalDate.MIN -> "Today"
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(dateFormat)
    }
}

/** "124000+3840.5" → "1,24,000+3,840.5" (Indian grouping for INR, groups of three otherwise). */
internal fun groupExpression(text: String, indian: Boolean): String =
    Regex("\\d+").replace(text) { m ->
        // Only group integer parts: skip digits that come right after a dot.
        if (m.range.first > 0 && text[m.range.first - 1] == '.') return@replace m.value
        groupDigits(m.value, indian)
    }

private fun groupDigits(digits: String, indian: Boolean): String {
    if (digits.length <= 3) return digits
    val last3 = digits.takeLast(3)
    val rest = digits.dropLast(3)
    val size = if (indian) 2 else 3
    val groups = rest.reversed().chunked(size).map { it.reversed() }.reversed()
    return groups.joinToString(",") + "," + last3
}
