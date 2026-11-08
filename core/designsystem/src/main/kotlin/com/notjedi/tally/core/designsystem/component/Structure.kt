package com.notjedi.tally.core.designsystem.component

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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.designsystem.theme.Tone
import com.notjedi.tally.core.designsystem.theme.tone

/** Screen header: optional back button, title, trailing actions. */
@Composable
fun TallyTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    large: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) TallyIconButton(TallyIcons.Back, "Back", onBack)
        Text(
            title,
            style = if (large) TallyTheme.typography.titleLarge else TallyTheme.typography.titleSmall,
            color = TallyTheme.colors.content,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        actions()
    }
}

/** Bottom sheet in Tally colours: paper background, 32dp top corners, small handle. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TallyBottomSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    skipPartiallyExpanded: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = TallyTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded),
        containerColor = c.background,
        contentColor = c.content,
        scrimColor = c.scrim,
        shape = TallyShapes.Sheet,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(c.contentTertiary.copy(alpha = 0.5f)),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (title != null) Text(title, style = TallyTheme.typography.titleMedium, color = c.content)
            content()
        }
    }
}

/** Ink snackbar with a lime action ("Deleted · Undo"). */
@Composable
fun TallySnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    val c = TallyTheme.colors
    SnackbarHost(state, modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = TallyShapes.Control,
            containerColor = c.inverseSurface,
            contentColor = c.onInverseSurface,
            actionColor = c.accentOnInverse,
            dismissActionContentColor = c.onInverseSurface,
        )
    }
}

/** Centered message with an optional action, for empty lists and first run. */
@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = TallyIcons.Receipt,
    action: String? = null,
    onAction: () -> Unit = {},
) {
    val c = TallyTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(TallyShapes.Card)
            .background(c.surface)
            .border(1.dp, c.border, TallyShapes.Card)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconTile(icon, c.accent, c.onAccent, size = 52.dp, iconSize = 24.dp, shape = TallyShapes.Control)
        Text(title, style = TallyTheme.typography.titleMedium, color = c.content, textAlign = TextAlign.Center)
        Text(body, style = TallyTheme.typography.bodySmall, color = c.contentSecondary, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(4.dp))
            TallyButton(action, onAction, style = TallyButtonStyle.Primary, icon = TallyIcons.Plus)
        }
    }
}

/** A settings/list row: icon, title, optional value, chevron or trailing slot. */
@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    value: String? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = c.contentSecondary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = t.bodyStrong, color = c.content)
            if (subtitle != null) Text(subtitle, style = t.caption, color = c.contentTertiary)
        }
        if (value != null) Text(value, style = t.bodySmall, color = c.contentSecondary)
        when {
            trailing != null -> trailing()
            onClick != null -> Icon(TallyIcons.ChevronRight, null, Modifier.size(18.dp), tint = c.contentTertiary)
        }
    }
}

/** Rounded-square initials tile for merchants without a logo. */
@Composable
fun MonogramTile(initials: String, tone: Tone, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val tc = TallyTheme.colors.tone(tone)
    Box(
        modifier.size(size).clip(TallyShapes.Tile).background(tc.container),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials, style = TallyTheme.typography.labelSmall.copy(fontSize = (size.value * 0.34f).sp), color = tc.content)
    }
}

/** Row of tone swatches; the selected one gets an ink ring. */
@Composable
fun TonePicker(selected: Tone, onSelect: (Tone) -> Unit, modifier: Modifier = Modifier) {
    val c = TallyTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Tone.entries.forEach { tone ->
            val tc = c.tone(tone)
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tc.container)
                    .border(if (tone == selected) 2.5.dp else 1.dp, if (tone == selected) c.content else c.border, CircleShape)
                    .clickable { onSelect(tone) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(tc.content))
            }
        }
    }
}

/** Grid of icon tiles to choose a category icon. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPickerGrid(
    icons: List<Pair<String, ImageVector>>,
    selectedKey: String?,
    tone: Tone,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = TallyTheme.colors
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        icons.forEach { (key, icon) ->
            Box(
                Modifier
                    .clip(TallyShapes.Tile)
                    .border(if (key == selectedKey) 2.dp else 0.dp, if (key == selectedKey) c.content else Color.Transparent, TallyShapes.Tile)
                    .clickable { onSelect(key) },
            ) {
                IconTile(icon, tone)
            }
        }
    }
}

/** One identifier of a person/merchant: kind icon, value, where it came from, remove. */
@Composable
fun AliasRow(
    icon: ImageVector,
    value: String,
    source: String,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null,
) {
    val c = TallyTheme.colors
    Row(
        modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, Tone.Neutral, size = 34.dp, iconSize = 16.dp, shape = TallyShapes.TileSmall)
        Text(value, style = TallyTheme.typography.bodyStrong, color = c.content, modifier = Modifier.weight(1f), maxLines = 1)
        TallyPill(source, c.background, c.contentSecondary)
        if (onRemove != null) {
            Spacer(Modifier.width(2.dp))
            Icon(TallyIcons.Close, "Remove", Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).clickable(onClick = onRemove), tint = c.contentTertiary)
        }
    }
}
