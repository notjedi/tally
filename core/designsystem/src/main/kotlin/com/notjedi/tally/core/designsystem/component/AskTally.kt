package com.notjedi.tally.core.designsystem.component

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme

/**
 * Where the chat is drawn.
 * [Inverse] = the dark "Ask Tally" card on Insights. [Default] = a full-screen chat on the page background.
 */
enum class ChatSurface { Inverse, Default }

@Immutable
private data class ChatColors(
    val text: Color,
    val textMuted: Color,
    val userBubble: Color,
    val onUserBubble: Color,
    val field: Color,
    val fieldBorder: Color?,
    val chip: Color,
    val chipBorder: Color?,
    val onChip: Color,
    val accent: Color,
)

@Composable
private fun chatColors(surface: ChatSurface): ChatColors {
    val c = TallyTheme.colors
    return when (surface) {
        ChatSurface.Inverse -> ChatColors(
            text = c.onInverseSurface,
            textMuted = c.onInverseSurface.copy(alpha = 0.6f),
            userBubble = c.inverseSurfaceRaised,
            onUserBubble = c.onInverseSurface,
            field = c.onInverseSurface.copy(alpha = 0.08f),
            fieldBorder = null,
            chip = c.inverseSurfaceRaised,
            chipBorder = null,
            onChip = c.onInverseSurface,
            accent = c.accentOnInverse,
        )
        ChatSurface.Default -> ChatColors(
            text = c.content,
            textMuted = c.contentSecondary,
            userBubble = c.inverseSurface,
            onUserBubble = c.onInverseSurface,
            field = c.surface,
            fieldBorder = c.border,
            chip = c.surface,
            chipBorder = c.border,
            onChip = c.content,
            accent = c.accentOnSurface,
        )
    }
}

/** Sparkle tile + "Ask Tally" + optional "On-device" lock pill. */
@Composable
fun AskTallyHeader(
    modifier: Modifier = Modifier,
    surface: ChatSurface = ChatSurface.Inverse,
    onDevice: Boolean = true,
) {
    val c = TallyTheme.colors
    val cc = chatColors(surface)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(TallyIcons.Sparkle, c.accent, c.onAccent, size = 30.dp, iconSize = 16.dp, shape = TallyShapes.TileSmall)
        Text("Ask Tally", style = TallyTheme.typography.label, color = cc.text, modifier = Modifier.weight(1f))
        if (onDevice) {
            TallyPill("On-device", cc.chip, cc.onChip, icon = TallyIcons.Lock, border = cc.chipBorder)
        }
    }
}

/** The user's question, right-aligned. */
@Composable
fun UserMessage(text: String, modifier: Modifier = Modifier, surface: ChatSurface = ChatSurface.Inverse) {
    val cc = chatColors(surface)
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text = text,
            style = TallyTheme.typography.bodySmall,
            color = cc.onUserBubble,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp))
                .background(cc.userBubble)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/**
 * Tally's answer. Optional big [headline] figure (e.g. "₹6,240") with a [headlineCaption],
 * then the explanation and follow-up [suggestions].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantMessage(
    body: String,
    modifier: Modifier = Modifier,
    surface: ChatSurface = ChatSurface.Inverse,
    headline: String? = null,
    headlineCaption: String? = null,
    suggestions: List<ChatSuggestion> = emptyList(),
    onSuggestion: (ChatSuggestion) -> Unit = {},
) {
    val cc = chatColors(surface)
    val t = TallyTheme.typography
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (headline != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text(headline, style = t.amountMedium, color = cc.accent)
                if (headlineCaption != null) {
                    Text(headlineCaption, style = t.caption, color = cc.textMuted, modifier = Modifier.padding(bottom = 4.dp))
                }
            }
        }
        Text(body, style = t.bodySmall.copy(lineHeight = t.body.lineHeight), color = cc.text.copy(alpha = 0.9f))
        if (suggestions.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { s -> SuggestionChip(s, surface, onClick = { onSuggestion(s) }) }
            }
        }
    }
}

/** A tappable follow-up. [action] chips get a plus icon and the accent colour (they change something). */
@Immutable
data class ChatSuggestion(val label: String, val action: Boolean = false, val icon: ImageVector? = null)

@Composable
fun SuggestionChip(
    suggestion: ChatSuggestion,
    surface: ChatSurface = ChatSurface.Inverse,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    val cc = chatColors(surface)
    val fg = if (suggestion.action) cc.accent else cc.onChip
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(cc.chip)
            .then(if (cc.chipBorder != null) Modifier.border(1.dp, cc.chipBorder, CircleShape) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = suggestion.icon ?: if (suggestion.action) TallyIcons.Plus else null
        if (icon != null) Icon(icon, null, Modifier.size(12.dp), tint = fg)
        Text(suggestion.label, style = TallyTheme.typography.micro.copy(fontSize = TallyTheme.typography.caption.fontSize), color = fg)
    }
}

/** Three pulsing dots while the on-device model works. */
@Composable
fun ThinkingIndicator(modifier: Modifier = Modifier, surface: ChatSurface = ChatSurface.Inverse, label: String? = "Thinking on-device") {
    val cc = chatColors(surface)
    val transition = rememberInfiniteTransition(label = "thinking")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val a by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(600, delayMillis = i * 150), RepeatMode.Reverse),
                label = "dot$i",
            )
            Box(Modifier.size(7.dp).alpha(a).clip(CircleShape).background(cc.accent))
        }
        if (label != null) {
            Text(label, style = TallyTheme.typography.caption, color = cc.textMuted, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/** "Ask about your money…" field with mic and a lime send button. */
@Composable
fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    surface: ChatSurface = ChatSurface.Inverse,
    placeholder: String = "Ask about your money…",
    onMic: (() -> Unit)? = {},
) {
    val c = TallyTheme.colors
    val cc = chatColors(surface)
    val t = TallyTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(TallyShapes.Control)
            .background(cc.field)
            .then(if (cc.fieldBorder != null) Modifier.border(1.dp, cc.fieldBorder, TallyShapes.Control) else Modifier)
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = t.bodySmall, color = cc.textMuted.copy(alpha = 0.85f))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = t.bodySmall.copy(color = cc.text),
                cursorBrush = SolidColor(cc.accent),
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (onMic != null) {
            Icon(TallyIcons.Mic, "Voice input", Modifier.size(18.dp).clickable(onClick = onMic), tint = cc.text)
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(TallyShapes.ControlInner)
                .background(c.accent)
                .clickable(enabled = value.isNotBlank(), onClick = onSend)
                .alpha(if (value.isNotBlank()) 1f else 0.9f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TallyIcons.Send, "Send", Modifier.size(16.dp), tint = c.onAccent)
        }
    }
}

/**
 * The dark Ask Tally card from the Insights mockup: header, a conversation [content], then the input.
 * For a full-screen chat, use the same pieces with [ChatSurface.Default].
 */
@Composable
fun AskTallyCard(
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    onDevice: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(TallyTheme.colors.inverseSurface)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AskTallyHeader(onDevice = onDevice)
        content()
        ChatInputBar(input, onInputChange, onSend)
    }
}
