package com.notjedi.tally.feature.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sign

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

/** Cards drawn behind the top one. */
private const val BEHIND = 2
private const val LEAVE_MS = 300

/**
 * Lime repayment cards as a deck: the top card in full, the next ones peeking out underneath.
 * Swipe the top card left or right to send it to the back (it never dismisses: too easy to
 * misfile money). The buttons settle or dismiss; that card animates out and the next rises.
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
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val peekPx = with(density) { 12.dp.toPx() }

    // Deck order: cards you swiped go to the back. New money joins at the front.
    var rotated by remember { mutableStateOf(emptyList<String>()) }
    val ids = nudges.map { it.item.txnId.value }
    val kept = rotated.filter { it in ids }
    val order = ids.filter { it !in kept } + kept
    val byId = nudges.associateBy { it.item.txnId.value }
    val deck = order.mapNotNull { byId[it] }
    val staying = deck.filter { it.leaving == null }
    val top = staying.firstOrNull()

    // Depth 0 = front. A leaving card keeps its place while it animates out; the cards behind it
    // already move up, so the next one rises as the old one goes.
    fun depthOf(n: Nudge): Int = deck.takeWhile { it !== n }.count { it.leaving == null }

    val depth = remember { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    val leave = remember { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    // Each card has its own swipe offset, so the card you fling never drags a neighbour with it.
    val offsets = remember { mutableStateMapOf<String, Animatable<Float, AnimationVector1D>>() }
    fun offsetOf(id: String) = offsets.getOrPut(id) { Animatable(0f) }
    var width by remember { mutableStateOf(1f) }
    val topX = top?.let { offsetOf(it.item.txnId.value).value } ?: 0f
    val drag = (abs(topX) / (width * 0.35f)).coerceIn(0f, 1f)
    val latest by rememberUpdatedState(deck)
    // How far the card leaving from the front has gone (0 = none leaving).
    val frontLeave = deck.filter { it.leaving != null && depthOf(it) == 0 }
        .maxOfOrNull { leave[it.item.txnId.value]?.value ?: 0f } ?: 0f

    deck.forEach { n ->
        val id = n.item.txnId.value
        key(id) {
            val target = depthOf(n).toFloat()
            val d = depth.getOrPut(id) { Animatable(target) }
            LaunchedEffect(target) { d.animateTo(target, TallyMotion.standard()) }
            if (n.leaving != null) {
                LaunchedEffect(id) {
                    val a = leave.getOrPut(id) { Animatable(0f) }
                    // Coming back from Attribute: let the screen settle before the card goes.
                    if (n.leaving == Leave.SETTLED) delay(TallyMotion.DURATION.toLong())
                    val lastOne = latest.none { it.leaving == null }
                    var left = false
                    coroutineScope {
                        launch { a.animateTo(1f, TallyMotion.standard(LEAVE_MS)) }
                        // The very last card: start folding the section mid-fade, as one motion.
                        if (lastOne) launch { delay(LEAVE_MS / 2L); left = true; onLeft(n.item.txnId) }
                    }
                    if (!left) onLeft(n.item.txnId)
                }
            }
            DisposableEffect(id) { onDispose { depth.remove(id); leave.remove(id); offsets.remove(id) } }
        }
    }

    fun sendTopToBack(direction: Float) {
        val card = top ?: return
        if (staying.size < 2) return
        val id = card.item.txnId.value
        val x = offsetOf(id)
        scope.launch {
            x.animateTo(direction * width * 1.15f, TallyMotion.standard(220))
            // The cards behind already came forward with your drag: keep them where they are,
            // instead of snapping back a step and moving up again.
            val shift = (abs(x.value) / (width * 0.35f)).coerceIn(0f, 1f)
            staying.drop(1).forEach { o -> depth[o.item.txnId.value]?.let { d -> d.snapTo((d.value - shift).coerceAtLeast(0f)) } }
            // It rises into the back of the deck from underneath.
            depth[id]?.snapTo(staying.size.toFloat())
            rotated = order.filter { it != id } + id
            x.snapTo(0f)
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Going to a single card: the header folds away so Recent below doesn't jump.
        androidx.compose.animation.AnimatedVisibility(
            staying.size > 1,
            enter = androidx.compose.animation.expandVertically(TallyMotion.standard()) + androidx.compose.animation.fadeIn(TallyMotion.standard()),
            exit = androidx.compose.animation.shrinkVertically(TallyMotion.standard()) + androidx.compose.animation.fadeOut(TallyMotion.standard(TallyMotion.FADE_OUT)),
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Repayments?", style = t.label, color = c.content)
                val total = staying.size.coerceAtLeast(2)
                // Where the top card sits in newest-first order.
                val pos = top?.let { tp -> ids.filter { id -> byId[id]?.leaving == null }.indexOf(tp.item.txnId.value) + 1 } ?: 1
                Text("  ${pos.coerceIn(1, total)} of $total", style = t.captionStrong, color = c.contentTertiary, modifier = Modifier.weight(1f))
                Text(
                    "Clear all", style = t.captionStrong, color = c.contentSecondary,
                    modifier = Modifier.clip(TallyShapes.ControlInner).clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onDismissAll()
                    }.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // Room for the peeking edges, shrinking as the deck gets smaller.
        val behind = min(staying.size - 1, BEHIND).coerceAtLeast(0)
        val extra by androidx.compose.animation.core.animateDpAsState(12.dp * behind, TallyMotion.standard(), label = "deck")
        Box(Modifier.fillMaxWidth().padding(bottom = extra)) {
            deck.forEachIndexed { i, n ->
                val id = n.item.txnId.value
                val isTop = n === top
                key(id) {
                    Box(
                        Modifier
                            .zIndex((deck.size - i).toFloat())
                            .then(
                                if (isTop && staying.size > 1) Modifier.pointerInput(id) {
                                    width = size.width.toFloat()
                                    val tracker = VelocityTracker()
                                    detectHorizontalDragGestures(
                                        onDragStart = { tracker.resetTracking() },
                                        onHorizontalDrag = { change, amount ->
                                            tracker.addPosition(change.uptimeMillis, change.position)
                                            scope.launch { offsetOf(id).snapTo(offsetOf(id).value + amount) }
                                        },
                                        onDragEnd = {
                                            val v = tracker.calculateVelocity().x
                                            val ox = offsetOf(id).value
                                            if (abs(ox) > width * 0.3f || abs(v) > 1200f) {
                                                sendTopToBack(if (ox != 0f) sign(ox) else sign(v))
                                            } else {
                                                scope.launch { offsetOf(id).animateTo(0f, TallyMotion.touch()) }
                                            }
                                        },
                                        onDragCancel = { scope.launch { offsetOf(id).animateTo(0f, TallyMotion.touch()) } },
                                    )
                                } else Modifier,
                            )
                            .graphicsLayer {
                                val base = depth[id]?.value ?: depthOf(n).toFloat()
                                // While you drag the top card, the ones behind move forward with it.
                                val dd = if (isTop || n.leaving != null) base else (base - drag).coerceAtLeast(0f)
                                val p = leave[id]?.value ?: 0f
                                var s = 1f - 0.05f * dd.coerceAtMost(BEHIND.toFloat())
                                translationY = peekPx * dd.coerceAtMost(BEHIND.toFloat())
                                when (n.leaving) {
                                    Leave.INCOME -> { s *= 1f - 0.12f * p; translationY += 28.dp.toPx() * p }
                                    Leave.SETTLED -> { s *= 1f + 0.03f * p; translationY -= 36.dp.toPx() * p }
                                    null -> Unit
                                }
                                val ox = offsets[id]?.value ?: 0f
                                translationX = ox
                                rotationZ = (ox / width) * 8f
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(0.5f, 1f)
                                alpha = (1f - p) * (1f - (dd - BEHIND).coerceIn(0f, 1f))
                            },
                    ) {
                        val dd = if (isTop || n.leaving != null) (depth[id]?.value ?: 0f) else ((depth[id]?.value ?: 0f) - drag).coerceAtLeast(0f)
                        RepaymentCard(
                            n.item,
                            // Cards behind are plain lime layers; their text fades in as they come forward.
                            // Under a card that's leaving, wait until it's mostly gone so the two texts never overlap.
                            contentAlpha = (1f - dd * 2f).coerceIn(0f, 1f) *
                                (if (n.leaving != null) (1f - (leave[id]?.value ?: 0f) * 2f).coerceIn(0f, 1f) else 1f) *
                                (if (n.leaving == null && frontLeave > 0f) ((frontLeave - 0.5f) * 2f).coerceIn(0f, 1f) else 1f),
                            // Each layer down is a shade darker, so the deck reads as separate cards.
                            container = androidx.compose.ui.graphics.lerp(c.accent, c.inverseSurface, 0.13f * dd.coerceAtMost(BEHIND.toFloat())),
                            onAttribute = { if (isTop) onAttribute(it) },
                            onDismiss = { if (isTop) onDismiss(it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepaymentCard(item: QueueItem, contentAlpha: Float, container: androidx.compose.ui.graphics.Color, onAttribute: (TxnId) -> Unit, onDismiss: (TxnId) -> Unit) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    val fmt = LocalMoneyFormatter.current
    val haptic = LocalHapticFeedback.current
    val first = item.person.name.substringBefore(' ')
    Column(
        Modifier.fillMaxWidth().clip(TallyShapes.Card).background(container).padding(18.dp).graphicsLayer { alpha = contentAlpha },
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
