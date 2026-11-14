package com.notjedi.tally.core.designsystem.component

import android.os.SystemClock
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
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
    /** Scroll the whole sheet when its content can outgrow the screen. Off for sheets with their own lazy list. */
    scrollable: Boolean = false,
    /** Pinned under the content (e.g. Save): stays visible while the content scrolls and above the keyboard. */
    footer: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = TallyTheme.colors
    val movement = remember { SheetMovement() }
    val sheetState = rememberTallySheetState(skipPartiallyExpanded) { target -> !(target == SheetValue.Hidden && movement.wasJustMovingUp()) }
    LaunchedEffect(sheetState) {
        snapshotFlow { runCatching { sheetState.requireOffset() }.getOrNull() }.collect { movement.record(it) }
    }
    // Picks inside the sheet close it with a slide-down first (see rememberSheetClose), not by vanishing.
    // Material's own hide is faster than the app's standard motion and its speed can't be set, so the
    // sheet draws its own surface and slides it down at TallyMotion speed while the scrim fades.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val closing = remember { androidx.compose.animation.core.Animatable(0f) }
    val closer = remember(sheetState) {
        SheetCloser { after ->
            if (closing.isRunning || closing.value > 0f) return@SheetCloser
            scope.launch { closing.animateTo(1f, TallyMotion.standard()) }.invokeOnCompletion { after() }
        }
    }
    var sheetHeight by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = c.content,
        tonalElevation = 0.dp,
        scrimColor = c.scrim.copy(alpha = c.scrim.alpha * (1f - closing.value)),
        shape = TallyShapes.Sheet,
        dragHandle = null,
        // The surface is drawn below (so it can slide); let it reach under the navigation bar.
        contentWindowInsets = { androidx.compose.foundation.layout.WindowInsets(0) },
    ) {
        androidx.compose.runtime.CompositionLocalProvider(LocalSheetCloser provides closer) {
        Column(
            Modifier.fillMaxWidth()
                // A tall sheet stops below the status bar, so its title never sits under the clock.
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                .onSizeChanged { sheetHeight = it.height }
                .graphicsLayer { translationY = sheetHeight * closing.value }
                .clip(TallyShapes.Sheet).background(c.background)
                .navigationBarsPadding().then(if (scrollable) Modifier.imePadding() else Modifier),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(c.contentTertiary.copy(alpha = 0.5f)),
            )
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false)
                    .then(if (scrollable) Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier)
                    .padding(horizontal = 20.dp).padding(bottom = if (footer == null) 16.dp else 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (title != null) Text(title, style = TallyTheme.typography.titleMedium, color = c.content)
                content()
            }
            if (footer != null) {
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    footer()
                }
            }
        }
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

/**
 * Which way the sheet was last moving. Material settles a released sheet by how far it is from
 * where the drag started, so once you've pulled it 56dp down it closes even if you were moving
 * back up. This lets the sheet refuse that close.
 */
private class SheetMovement {
    private var last: Float? = null
    private var movingUp = false
    private var at = 0L

    fun record(offset: Float?) {
        val prev = last
        last = offset
        if (offset == null || prev == null || offset == prev) return
        movingUp = offset < prev
        at = SystemClock.uptimeMillis()
    }

    /** True only right after an upward move, so tapping outside or Back still closes it. */
    fun wasJustMovingUp() = movingUp && SystemClock.uptimeMillis() - at < 150
}

/** Material's sheet state with a close-veto hook ([confirm]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun rememberTallySheetState(skipPartiallyExpanded: Boolean, confirm: (SheetValue) -> Boolean): SheetState {
    val density = LocalDensity.current
    val positional = { with(density) { 56.dp.toPx() } }
    val velocity = { with(density) { 125.dp.toPx() } }
    return rememberSaveable(
        skipPartiallyExpanded,
        saver = SheetState.Saver(skipPartiallyExpanded, positional, velocity, confirmValueChange = confirm, skipHiddenState = false),
    ) {
        SheetState(skipPartiallyExpanded, positional, velocity, confirmValueChange = confirm)
    }
}

/**
 * What a screen shows while its data loads: its plain background. Screens slide in while they
 * load, so drawing nothing would make the slide invisible and the screen pop in at the end.
 */
@Composable
fun LoadingScreen() {
    Box(Modifier.fillMaxSize().background(TallyTheme.colors.background))
}

/** Closes the sheet it's inside with its slide-down animation, then runs [after]. */
fun interface SheetCloser {
    fun close(after: () -> Unit)
}

/** Inside a [TallyBottomSheet]: animate out first. Outside one: just run. */
val LocalSheetCloser = androidx.compose.runtime.staticCompositionLocalOf { SheetCloser { it() } }

/** Wrap a pick or Done inside a sheet: `closeSheet { onPick(x) }`. */
@Composable
fun rememberSheetClose(): (() -> Unit) -> Unit {
    val closer = LocalSheetCloser.current
    return remember(closer) { { after -> closer.close(after) } }
}
