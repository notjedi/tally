package com.notjedi.tally.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.ledger.TxnId
import com.notjedi.tally.core.model.split.QueueItem
import com.notjedi.tally.core.ui.CounterpartyAvatar
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import kotlin.math.absoluteValue

/**
 * Lime repayment cards. Several sit side by side: swipe left/right to move between them, with the
 * next card's edge peeking in. Each card settles or dismisses on its own; Clear all dismisses every one.
 * Nothing is matched until you pick, and no swipe ever dismisses (too easy to misfile money).
 */
@Composable
internal fun RepaymentStack(items: List<QueueItem>, onAttribute: (TxnId) -> Unit, onDismiss: (TxnId) -> Unit, onDismissAll: () -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val haptic = LocalHapticFeedback.current
    val pager = rememberPagerState { items.size }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (items.size > 1) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Repayments?", style = t.label, color = c.content)
                Text(
                    "  ${(pager.currentPage + 1).coerceAtMost(items.size)} of ${items.size}",
                    style = t.captionStrong, color = c.contentTertiary, modifier = Modifier.weight(1f),
                )
                Text(
                    "Clear all", style = t.captionStrong, color = c.contentSecondary,
                    modifier = Modifier.clip(TallyShapes.ControlInner).clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDismissAll()
                    }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        HorizontalPager(
            state = pager,
            key = { items.getOrNull(it)?.txnId?.value ?: it },
            // The next card's edge peeks in so it's clear there's more.
            contentPadding = PaddingValues(end = if (items.size > 1) 28.dp else 0.dp),
            pageSpacing = 10.dp,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val item = items.getOrNull(page) ?: return@HorizontalPager
            Box(
                Modifier.graphicsLayer {
                    // Cards away from the centre shrink a touch, following your finger.
                    val off = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    val s = 1f - 0.04f * off
                    scaleX = s
                    scaleY = s
                },
            ) {
                RepaymentCard(item, onAttribute = onAttribute, onDismiss = onDismiss)
            }
        }
    }
}

@Composable
private fun RepaymentCard(item: QueueItem, onAttribute: (TxnId) -> Unit, onDismiss: (TxnId) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val haptic = LocalHapticFeedback.current
    val first = item.person.name.substringBefore(' ')
    Column(
        Modifier.fillMaxWidth().clip(TallyShapes.Card).background(c.accent).padding(18.dp),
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
            TallyButton("Settle splits", { onAttribute(item.txnId) }, icon = TallyIcons.Split, modifier = Modifier.weight(1.3f))
            Box(
                Modifier.weight(1f).height(48.dp).clip(TallyShapes.Control).background(c.onAccent.copy(alpha = 0.08f))
                    .clickable {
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
