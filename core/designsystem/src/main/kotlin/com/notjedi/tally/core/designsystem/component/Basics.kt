package com.notjedi.tally.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyPalette
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.designsystem.theme.Tone
import com.notjedi.tally.core.designsystem.theme.tone

/** Rounded-square icon tile used for categories and actions. */
@Composable
fun IconTile(
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    shape: Shape = TallyShapes.Tile,
) {
    Box(
        modifier = modifier.size(size).clip(shape).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = content)
    }
}

@Composable
fun IconTile(
    icon: ImageVector,
    tone: Tone,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    shape: Shape = TallyShapes.Tile,
) {
    val c = TallyTheme.colors.tone(tone)
    IconTile(icon, c.container, c.content, modifier, size, iconSize, shape)
}

/** Small rounded badge: "Split · 4", "Recurring", "Over". */
@Composable
fun TallyPill(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    border: Color? = null,
    padding: PaddingValues = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
    textStyle: TextStyle = TallyTheme.typography.micro,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(container)
            .then(if (border != null) Modifier.border(1.dp, border, CircleShape) else Modifier)
            .padding(padding),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(12.dp), tint = content)
        // Pills never wrap onto a second line.
        Text(text, style = textStyle, color = content, maxLines = 1, softWrap = false)
    }
}

@Composable
fun TallyPill(text: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = TallyTheme.colors.tone(tone)
    TallyPill(text, c.container, c.content, modifier, icon)
}

/** Lilac badge that marks anything split. */
@Composable
fun SplitPill(text: String, modifier: Modifier = Modifier) {
    val c = TallyTheme.colors
    TallyPill(text, c.splitContainer, c.splitStrong, modifier, icon = TallyIcons.Split)
}

/** Neutral outlined pill used for metadata ("HDFC ••4521"). */
@Composable
fun MetaPill(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = TallyTheme.colors
    TallyPill(
        text = text,
        container = c.surface,
        content = c.content,
        modifier = modifier,
        icon = icon,
        border = c.border,
        padding = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** Initials avatar. [selected] draws an ink ring with a lime check. */
@Composable
fun TallyAvatar(
    initials: String,
    container: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    ring: Color? = null,
    selected: Boolean = false,
    initialsColor: Color? = null,
) {
    val c = TallyTheme.colors
    val fg = initialsColor ?: if (container.luminance() > 0.4f) TallyPalette.Ink else c.content
    Box(modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(container)
                .then(
                    when {
                        selected -> Modifier.border(2.5.dp, c.content, CircleShape)
                        ring != null -> Modifier.border(2.dp, ring, CircleShape)
                        else -> Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initials,
                style = TallyTheme.typography.labelSmall.copy(fontSize = (size.value * 0.36f).sp),
                color = fg,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(c.accent)
                    .border(2.dp, c.background, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(TallyIcons.Check, null, Modifier.size(12.dp), tint = c.onAccent)
            }
        }
    }
}

data class AvatarSpec(val initials: String, val container: Color)

/** Overlapping avatars, e.g. people in a group. */
@Composable
fun AvatarStack(
    people: List<AvatarSpec>,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    ring: Color = TallyTheme.colors.surface,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(-(size * 0.25f))) {
        people.forEach { TallyAvatar(it.initials, it.container, size = size, ring = ring) }
    }
}

/** 44dp round icon button with an optional red dot. */
@Composable
fun TallyIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
) {
    val c = TallyTheme.colors
    Box(modifier.size(44.dp)) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(c.surface)
                .border(1.dp, c.border, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, Modifier.size(20.dp), tint = c.content)
        }
        if (showDot) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-9).dp, y = 10.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(c.expense)
                    .border(2.dp, c.surface, CircleShape),
            )
        }
    }
}

enum class TallyButtonStyle { Primary, Accent, Secondary }

/** Full-height button. Primary = ink with lime icon, Accent = lime, Secondary = outlined card. */
@Composable
fun TallyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TallyButtonStyle = TallyButtonStyle.Primary,
    icon: ImageVector? = null,
    trailing: String? = null,
) {
    val c = TallyTheme.colors
    val (bg, fg, iconTint) = when (style) {
        TallyButtonStyle.Primary -> Triple(c.inverseSurface, c.onInverseSurface, c.accentOnInverse)
        TallyButtonStyle.Accent -> Triple(c.accent, c.onAccent, c.onAccent)
        TallyButtonStyle.Secondary -> Triple(c.surface, c.content, c.content)
    }
    Row(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(TallyShapes.Control)
            .background(bg)
            .then(if (style == TallyButtonStyle.Secondary) Modifier.border(1.dp, c.border, TallyShapes.Control) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (trailing == null) Alignment.CenterHorizontally else Alignment.Start),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(18.dp), tint = iconTint)
        Text(text, style = TallyTheme.typography.label, color = fg)
        if (trailing != null) {
            Spacer(Modifier.weight(1f))
            Text(trailing, style = TallyTheme.typography.labelSmall, color = iconTint)
        }
    }
}

/** White card with hairline border. */
@Composable
fun TallyCard(
    modifier: Modifier = Modifier,
    container: Color = TallyTheme.colors.surface,
    bordered: Boolean = true,
    shape: Shape = TallyShapes.Card,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(shape)
            .background(container)
            .then(if (bordered) Modifier.border(1.dp, TallyTheme.colors.border, shape) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun TallyDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = 1.dp, color = TallyTheme.colors.border)
}

/** "Budgets ............ All 7" */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = TallyTheme.typography.titleMedium, color = TallyTheme.colors.content)
        Spacer(Modifier.weight(1f))
        if (action != null) {
            Text(
                action,
                style = TallyTheme.typography.captionStrong.copy(fontSize = 13.sp),
                color = TallyTheme.colors.contentSecondary,
                modifier = Modifier.clickable(onClick = onAction),
            )
        }
    }
}

/** "TODAY · TUE 24 ............ −₹4,078" */
@Composable
fun GroupLabel(label: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label.uppercase(), style = TallyTheme.typography.overline, color = TallyTheme.colors.contentTertiary)
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = TallyTheme.typography.captionStrong, color = TallyTheme.colors.contentTertiary)
        }
    }
}
