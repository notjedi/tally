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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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

/** How a card leaves: "It's income" files it away (sinks); settling sends it off (lifts). */
enum class Leave { INCOME, SETTLED }

/** A card on Home. [leaving] set = it's no longer in the queue and is animating out. */
data class Nudge(val item: QueueItem, val leaving: Leave? = null)

/**
 * Keeps cards that just left the queue in their old place so they can animate out, instead of
 * vanishing. [onGone] hears about each one once.
 */
internal class NudgeTracker(private val onGone: (List<QueueItem>) -> Map<String, Nudge>) {
    private var last: List<QueueItem>? = null
    private var order: List<String> = emptyList()

    fun merge(queue: List<QueueItem>, leavingNow: Map<String, Nudge>): List<Nudge> {
        val prev = last
        last = queue
        var leaving = leavingNow
        if (prev != null) {
            val gone = prev.filter { p -> queue.none { it.txnId == p.txnId } && p.txnId.value !in leaving }
            // Keep them in this very emission; the stored map catches up on the next one.
            if (gone.isNotEmpty()) leaving = leaving + onGone(gone)
        }
        val result = queue.map { Nudge(it) }.toMutableList()
        // Put each leaving card back where it was.
        leaving.values.filter { l -> queue.none { it.txnId == l.item.txnId } }
            .sortedBy { order.indexOf(it.item.txnId.value) }
            .forEach { l -> result.add(order.indexOf(l.item.txnId.value).coerceIn(0, result.size), l) }
        order = result.map { it.item.txnId.value }
        return result
    }
}

/**
 * Lime repayment cards. Several sit side by side: swipe left/right to move between them, with the
 * next card's edge peeking in. Each card settles or dismisses on its own; Clear all dismisses every one.
 * When a card leaves it animates out and the next one slides into its place.
 * Nothing is matched until you pick, and no swipe ever dismisses (too easy to misfile money).
 */
@Composable
internal fun RepaymentStack(
    nudges: List<Nudge>,
    onAttribute: (TxnId) -> Unit,
    onDismiss: (TxnId) -> Unit,
    onDismissAll: () -> Unit,
    onLeft: (TxnId) -> Unit,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val haptic = LocalHapticFeedback.current
    val pager = rememberPagerState { nudges.size }
    val latest by rememberUpdatedState(nudges)
    val progress = remember { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    val staying = nudges.count { it.leaving == null }
    val peek by androidx.compose.animation.core.animateDpAsState(if (staying > 1) 28.dp else 0.dp, TallyMotion.standard(), label = "peek")

    nudges.filter { it.leaving != null }.forEach { n ->
        val id = n.item.txnId.value
        key(id) {
            LaunchedEffect(id) {
                val anim = progress.getOrPut(id) { Animatable(0f) }
                // Coming back from Attribute: let the screen settle before the card goes.
                if (n.leaving == Leave.SETTLED) delay(TallyMotion.DURATION.toLong())
                val page = latest.indexOfFirst { it.item.txnId.value == id }
                // Slide the nearest card that's staying into view: the next one, else the previous.
                val neighbor = if (page == pager.currentPage) {
                    (page + 1 until latest.size).firstOrNull { latest[it].leaving == null }
                        ?: (page - 1 downTo 0).firstOrNull { latest[it].leaving == null }
                } else null
                // The very last card: start folding the section while it's still fading, as one motion.
                val lastOne = latest.none { it.leaving == null }
                var left = false
                coroutineScope {
                    launch { anim.animateTo(1f, TallyMotion.standard(LEAVE_MS)) }
                    if (lastOne) launch {
                        delay(LEAVE_MS / 2L)
                        left = true
                        onLeft(n.item.txnId)
                    }
                    if (neighbor != null) launch {
                        delay(LEAVE_MS / 3L)
                        pager.animateScrollToPage(neighbor, animationSpec = TallyMotion.standard())
                    }
                }
                if (!left) onLeft(n.item.txnId)
            }
            // Drop its progress only once it's gone from the list, so it can't flash back for a frame.
            androidx.compose.runtime.DisposableEffect(id) { onDispose { progress.remove(id) } }
        }
    }

    // The pager keeps the card you're on by key when one before it is removed. If a removal lands
    // mid-scroll, settle onto the nearest card instead of stopping half-way.
    val ids = nudges.map { it.item.txnId.value }
    LaunchedEffect(ids) {
        snapshotFlow { pager.isScrollInProgress }.first { !it }
        if (pager.currentPageOffsetFraction != 0f) pager.animateScrollToPage(pager.currentPage, animationSpec = TallyMotion.standard())
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Going to a single card: the header folds away and the peek closes smoothly, so Recent
        // below doesn't jump.
        androidx.compose.animation.AnimatedVisibility(
            staying > 1,
            enter = androidx.compose.animation.expandVertically(TallyMotion.standard()) + androidx.compose.animation.fadeIn(TallyMotion.standard()),
            exit = androidx.compose.animation.shrinkVertically(TallyMotion.standard()) + androidx.compose.animation.fadeOut(TallyMotion.standard(TallyMotion.FADE_OUT)),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Repayments?", style = t.label, color = c.content)
                val total = staying.coerceAtLeast(2)
                // Cards before this one, plus this one (or the one sliding in to replace it).
                val shown = (nudges.take(pager.currentPage).count { it.leaving == null } + 1).coerceIn(1, total)
                Text("  $shown of $total", style = t.captionStrong, color = c.contentTertiary, modifier = Modifier.weight(1f))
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
            key = { nudges.getOrNull(it)?.item?.txnId?.value ?: it },
            // The next card's edge peeks in so it's clear there's more.
            contentPadding = PaddingValues(end = peek),
            pageSpacing = 10.dp,
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val n = nudges.getOrNull(page) ?: return@HorizontalPager
            val leave = progress[n.item.txnId.value]
            Box(
                Modifier.graphicsLayer {
                    // Cards away from the centre shrink a touch, following your finger.
                    val off = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    var s = 1f - 0.04f * off
                    val p = leave?.value ?: 0f
                    when (n.leaving) {
                        Leave.INCOME -> { s *= 1f - 0.12f * p; translationY = 28.dp.toPx() * p }
                        Leave.SETTLED -> { s *= 1f + 0.03f * p; translationY = -36.dp.toPx() * p }
                        null -> Unit
                    }
                    alpha = 1f - p
                    scaleX = s
                    scaleY = s
                },
            ) {
                RepaymentCard(
                    n.item,
                    onAttribute = { if (n.leaving == null) onAttribute(it) },
                    onDismiss = { if (n.leaving == null) onDismiss(it) },
                )
            }
        }
    }
}

private const val LEAVE_MS = 300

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
