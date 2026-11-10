package com.notjedi.tally.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import kotlinx.coroutines.delay

enum class SegmentedStyle {
    /** Selected segment is a white raised card (method picker, Plan tabs). */
    Raised,

    /** Selected segment is ink (Expense / Income / Transfer, Your share / Gross). */
    Inverse,
}

/** Segmented control. [fill] stretches segments equally across the width. */
@Composable
fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: SegmentedStyle = SegmentedStyle.Raised,
    fill: Boolean = true,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Row(
        modifier = modifier
            .clip(TallyShapes.Control)
            .background(c.border.copy(alpha = 0.7f))
            .padding(if (fill) 4.dp else 3.dp),
        horizontalArrangement = Arrangement.spacedBy(if (fill) 4.dp else 2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val bg = when {
                !selected -> Color.Transparent
                style == SegmentedStyle.Raised -> c.surface
                else -> c.inverseSurface
            }
            val fg = when {
                !selected -> c.contentSecondary
                style == SegmentedStyle.Raised -> c.content
                else -> c.onInverseSurface
            }
            Box(
                modifier = Modifier
                    .then(if (fill) Modifier.weight(1f) else Modifier)
                    .then(if (selected && style == SegmentedStyle.Raised) Modifier.shadow(2.dp, TallyShapes.ControlInner) else Modifier)
                    .clip(TallyShapes.ControlInner)
                    .background(bg)
                    .clickable { onSelect(i) }
                    .padding(horizontal = if (fill) 0.dp else 13.dp, vertical = if (fill) 10.dp else 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = if (selected) t.labelSmall else t.captionStrong.copy(fontSize = t.labelSmall.fontSize), color = fg)
            }
        }
    }
}

/** Filter chip with an optional count badge. */
@Composable
fun TallyFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
    countContainer: Color = TallyTheme.colors.splitContainer,
    countContent: Color = TallyTheme.colors.splitStrong,
    icon: ImageVector? = null,
) {
    val c = TallyTheme.colors
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) c.inverseSurface else c.surface)
            .then(if (selected) Modifier else Modifier.border(1.dp, c.border, CircleShape))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (selected) c.onInverseSurface else c.content
        if (icon != null) Icon(icon, null, Modifier.size(14.dp), tint = if (selected) c.accent else fg)
        Text(text, style = TallyTheme.typography.captionStrong.copy(fontSize = TallyTheme.typography.labelSmall.fontSize), color = fg)
        if (count != null) {
            TallyPill(count.toString(), countContainer, countContent, padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 1.dp))
        }
    }
}

/** Pill switch. Ink when on (lilac inside split surfaces). */
@Composable
fun TallySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    checkedColor: Color = TallyTheme.colors.content,
) {
    val c = TallyTheme.colors
    val knob by animateDpAsState(if (checked) 21.dp else 3.dp, label = "knob")
    Box(
        modifier = modifier
            .size(width = 44.dp, height = 26.dp)
            .clip(CircleShape)
            .background(if (checked) checkedColor else c.border)
            .clickable { onCheckedChange(!checked) },
    ) {
        Box(
            Modifier
                .offset(x = knob, y = 3.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (checked) c.background else c.surface),
        )
    }
}

/** Search field: "Search merchant, note or ₹ amount". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TallySearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onMic: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography

    // Closing the keyboard (Back) also leaves the field, so the cursor stops blinking. Only once
    // the keyboard has been up: right after the field takes focus it hasn't opened yet.
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var keyboardShown by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(focused, imeVisible) {
        when {
            !focused -> keyboardShown = false
            imeVisible -> keyboardShown = true
            keyboardShown -> focus.clearFocus()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(TallyShapes.Field)
            .background(c.surface)
            .border(1.dp, c.border, TallyShapes.Field)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(TallyIcons.Search, null, Modifier.size(18.dp), tint = c.contentTertiary)
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = t.bodySmall.copy(fontSize = t.body.fontSize), color = c.contentTertiary)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = t.body.copy(color = c.content),
                cursorBrush = SolidColor(c.content),
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        if (onMic != null) {
            Icon(TallyIcons.Mic, "Voice search", Modifier.size(18.dp).clickable(onClick = onMic), tint = c.contentTertiary)
        }
    }
}

sealed interface KeypadKey {
    data class Digit(val value: Char) : KeypadKey
    data class Operator(val symbol: Char) : KeypadKey
    data object Delete : KeypadKey
    data object Done : KeypadKey
}

private val KeypadRows: List<List<KeypadKey>> = listOf(
    listOf(KeypadKey.Digit('1'), KeypadKey.Digit('2'), KeypadKey.Digit('3'), KeypadKey.Operator('+')),
    listOf(KeypadKey.Digit('4'), KeypadKey.Digit('5'), KeypadKey.Digit('6'), KeypadKey.Operator('−')),
    listOf(KeypadKey.Digit('7'), KeypadKey.Digit('8'), KeypadKey.Digit('9'), KeypadKey.Operator('×')),
    listOf(KeypadKey.Digit('.'), KeypadKey.Digit('0'), KeypadKey.Delete, KeypadKey.Done),
)

/** Calculator keypad from "Add transaction". */
@Composable
fun TallyKeypad(onKey: (KeypadKey) -> Unit, modifier: Modifier = Modifier) {
    val c = TallyTheme.colors
    val haptic = LocalHapticFeedback.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KeypadRows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val bg = when (key) {
                        KeypadKey.Done -> c.accent
                        is KeypadKey.Operator -> c.border
                        else -> c.surface
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .then(if (key is KeypadKey.Digit || key == KeypadKey.Delete) Modifier.shadow(1.dp, TallyShapes.Key) else Modifier)
                            .clip(TallyShapes.Key)
                            .background(bg)
                            .clickable {
                                // Done gets its own confirm or reject buzz from the screen.
                                if (key != KeypadKey.Done) haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                                onKey(key)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (key) {
                            is KeypadKey.Digit -> Text(key.value.toString(), style = TallyTheme.typography.key, color = c.content)
                            is KeypadKey.Operator -> Text(key.symbol.toString(), style = TallyTheme.typography.key, color = c.contentSecondary)
                            KeypadKey.Delete -> Icon(TallyIcons.Backspace, "Delete", Modifier.size(22.dp), tint = c.content)
                            KeypadKey.Done -> Icon(TallyIcons.Check, "Done", Modifier.size(26.dp), tint = c.onAccent)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Text-cursor bar shown after the entered amount. Blinks like Android's own cursor (500ms on,
 * 500ms off) and turns solid again each time [restartKey] changes, so it stays lit while you type.
 * [visible] false hides it without moving the amount, e.g. while another field has the keyboard.
 */
@Composable
fun AmountCaret(modifier: Modifier = Modifier, visible: Boolean = true, restartKey: Any? = null) {
    var lit by remember { mutableStateOf(true) }
    LaunchedEffect(visible, restartKey) {
        lit = visible
        while (visible) {
            delay(CARET_BLINK_MS)
            lit = !lit
        }
    }
    Box(
        modifier
            .graphicsLayer { alpha = if (lit) 1f else 0f }
            .width(3.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(TallyTheme.colors.accent),
    )
}

private const val CARET_BLINK_MS = 500L

/** Labelled single-line field in a card ("Name", "Opening balance"). */
@Composable
fun TallyTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    prefix: String? = null,
    isError: Boolean = false,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Column(
        modifier
            .fillMaxWidth()
            .clip(TallyShapes.Field)
            .background(c.surface)
            .border(1.dp, if (isError) c.expense else c.border, TallyShapes.Field)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label, style = t.caption, color = if (isError) c.expense else c.contentTertiary)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (prefix != null) Text(prefix, style = t.bodyStrong, color = c.contentSecondary, modifier = Modifier.padding(end = 4.dp))
            Box(Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = t.body, color = c.contentTertiary)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = t.bodyStrong.copy(color = c.content),
                    cursorBrush = SolidColor(c.content),
                    keyboardOptions = keyboardOptions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
