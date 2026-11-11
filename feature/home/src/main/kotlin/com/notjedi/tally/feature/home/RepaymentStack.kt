package com.notjedi.tally.feature.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.split.QueueItem
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import kotlin.math.min
import kotlin.math.roundToInt

private const val PEEK_CARDS = 2

/**
 * Lime repayment cards, stacked like a deck when there are several. Tap the stack to fan it out
 * into a list; each card settles or dismisses on its own, and Clear all dismisses every one.
 * Nothing is matched until you pick.
 */
@Composable
internal fun RepaymentStack(items: List<QueueItem>, onAttribute: (TxnId) -> Unit, onDismiss: (TxnId) -> Unit, onDismissAll: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val haptic = LocalHapticFeedback.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    if (items.size <= 1) expanded = false
    val p by animateFloatAsState(if (expanded) 1f else 0f, TallyMotion.standard(), label = "fan")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (items.size > 1) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${items.size} look like repayments", style = t.label, color = c.content, modifier = Modifier.weight(1f))
                Text(
                    "Clear all", style = t.captionStrong, color = c.contentSecondary,
                    modifier = Modifier.clip(TallyShapes.ControlInner).clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDismissAll()
                    }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
                Text(
                    if (expanded) "Show less" else "Show all", style = t.captionStrong, color = c.content,
                    modifier = Modifier.clip(TallyShapes.ControlInner).clickable { expanded = !expanded }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        val gap = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.roundToPx() }
        val peek = with(androidx.compose.ui.platform.LocalDensity.current) { 10.dp.roundToPx() }
        Layout(
            // Height follows the fan progress below; no animateContentSize on top (it would lag the cards).
            modifier = Modifier.fillMaxWidth(),
            content = {
                items.forEachIndexed { i, item ->
                    key(item.txnId.value) {
                        val depth = min(i, PEEK_CARDS + 1)
                        Box(
                            Modifier.zIndex((items.size - i).toFloat()).graphicsLayer {
                                // Collapsed: cards behind shrink a little and peek out at the bottom.
                                val s = 1f - (1f - p) * 0.05f * min(depth, PEEK_CARDS)
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                alpha = if (i > PEEK_CARDS) ((p - 0.6f) / 0.4f).coerceIn(0f, 1f) else 1f
                            },
                        ) {
                            val behind = i > 0 && !expanded
                            RepaymentCard(
                                item,
                                // Back cards are a touch darker so the deck reads as layers.
                                container = lerp(c.accent, c.inverseSurface, (1f - p) * 0.12f * min(depth, PEEK_CARDS)),
                                interactive = !behind,
                                // Back cards are plain lime layers until they fan out; their text and
                                // buttons fade in late so nothing pokes out from under the top card.
                                contentAlpha = if (i == 0) 1f else ((p - 0.6f) / 0.4f).coerceIn(0f, 1f),
                                onAttribute = onAttribute,
                                onDismiss = onDismiss,
                                // Tapping the collapsed deck fans it out.
                                onTapBehind = { expanded = true },
                            )
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val loose = constraints.copy(minHeight = 0)
            val placeables = measurables.map { it.measure(loose) }
            if (placeables.isEmpty()) return@Layout layout(constraints.maxWidth, 0) {}
            val top = placeables[0].height
            val expandedY = placeables.runningFold(0) { y, pl -> y + pl.height + gap }
            val collapsedY = placeables.mapIndexed { i, pl -> top + min(i, PEEK_CARDS) * peek - pl.height }
            val collapsedH = top + min(placeables.size - 1, PEEK_CARDS) * peek
            val expandedH = expandedY[placeables.size] - gap
            layout(constraints.maxWidth, (collapsedH + (expandedH - collapsedH) * p).roundToInt()) {
                placeables.forEachIndexed { i, pl ->
                    val y = collapsedY[i] + (expandedY[i] - collapsedY[i]) * p
                    pl.place(0, y.roundToInt())
                }
            }
        }
    }
}

@Composable
private fun RepaymentCard(
    item: QueueItem,
    container: androidx.compose.ui.graphics.Color,
    interactive: Boolean,
    contentAlpha: Float,
    onAttribute: (TxnId) -> Unit,
    onDismiss: (TxnId) -> Unit,
    onTapBehind: () -> Unit,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val haptic = LocalHapticFeedback.current
    val first = item.person.name.substringBefore(' ')
    Column(
        Modifier.fillMaxWidth().clip(TallyShapes.Card).background(container)
            .then(if (interactive) Modifier else Modifier.clickable(remember { MutableInteractionSource() }, null, onClick = onTapBehind))
            .padding(18.dp)
            .graphicsLayer { alpha = contentAlpha },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CounterpartyAvatar(item.person.name, item.person.kind, item.person.tone, item.person.photoPath, size = 40.dp)
            Column(Modifier.weight(1f)) {
                Text(
                    if (item.incoming) "$first sent ${fmt.format(item.amount)}" else "You paid $first ${fmt.format(item.amount)}",
                    style = t.label, color = c.onAccent,
                )
                Text(
                    if (item.incoming) "Paying back splits? Pick which ones." else "Paying back what you owe? Pick which ones.",
                    style = t.caption, color = c.onAccent.copy(alpha = 0.75f),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TallyButton("Settle splits", { if (interactive) onAttribute(item.txnId) else onTapBehind() }, icon = TallyIcons.Split, modifier = Modifier.weight(1.3f))
            Box(
                Modifier.weight(1f).height(48.dp).clip(TallyShapes.Control).background(c.onAccent.copy(alpha = 0.08f))
                    .clickable {
                        if (!interactive) return@clickable onTapBehind()
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDismiss(item.txnId)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (item.incoming) "It's income" else "Just spend", style = t.labelSmall, color = c.onAccent)
            }
        }
    }
}
