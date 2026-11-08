package com.notjedi.tally.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.designsystem.theme.Tone

/**
 * One transaction line: tile · title/subtitle/badges · amount/meta.
 * Used in Activity, Home "Today", and sheets.
 */
@Composable
fun TransactionRow(
    title: String,
    subtitle: String,
    amount: String,
    icon: ImageVector,
    tone: Tone,
    modifier: Modifier = Modifier,
    amountColor: Color = TallyTheme.colors.content,
    meta: String? = null,
    metaColor: Color = TallyTheme.colors.contentTertiary,
    onClick: (() -> Unit)? = null,
    badges: (@Composable RowScope.() -> Unit)? = null,
) = TransactionRow(
    title = title,
    subtitle = subtitle,
    amount = amount,
    leading = { IconTile(icon, tone) },
    modifier = modifier,
    amountColor = amountColor,
    meta = meta,
    metaColor = metaColor,
    onClick = onClick,
    badges = badges,
)

/** Same row with a custom 44dp leading slot (e.g. a person's photo avatar). */
@Composable
fun TransactionRow(
    title: String,
    subtitle: String,
    amount: String,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    amountColor: Color = TallyTheme.colors.content,
    meta: String? = null,
    metaColor: Color = TallyTheme.colors.contentTertiary,
    onClick: (() -> Unit)? = null,
    badges: (@Composable RowScope.() -> Unit)? = null,
) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = t.bodyStrong, color = c.content, maxLines = 1)
            Text(subtitle, style = t.caption, color = c.contentTertiary, maxLines = 1)
            if (badges != null) {
                Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), content = badges)
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(amount, style = t.label, color = amountColor, textAlign = TextAlign.End)
            if (meta != null) Text(meta, style = t.captionStrong.copy(fontSize = t.micro.fontSize * 1.09f), color = metaColor)
        }
    }
}

/** A weighted part of a [SegmentedMeter]. [weight] is any positive number (e.g. rupees). */
data class MeterSegment(val weight: Float, val color: Color)

/** Rounded segments with gaps: split allocation, category mix, people owed. */
@Composable
fun SegmentedMeter(
    segments: List<MeterSegment>,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    gap: Dp = 3.dp,
) {
    Row(modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.spacedBy(gap)) {
        segments.filter { it.weight > 0f }.forEach { s ->
            Box(
                Modifier
                    .weight(s.weight)
                    .height(height)
                    .clip(RoundedCornerShape(height / 2))
                    .background(s.color),
            )
        }
    }
}

/** Simple track + fill bar. */
@Composable
fun ProgressTrack(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    track: Color = TallyTheme.colors.border,
    height: Dp = 6.dp,
) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        drawRoundRect(color, size = Size(size.width * progress.coerceIn(0f, 1f), size.height), cornerRadius = r)
    }
}

/** Budget progress drawn as tally ticks — the brand's signature progress indicator. */
@Composable
fun TickProgress(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    ticks: Int = 12,
    empty: Color = TallyTheme.colors.border,
) {
    val filled = (progress.coerceIn(0f, 1f) * ticks).toInt().let { if (progress > 0f && it == 0) 1 else it }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(ticks) { i ->
            Box(
                Modifier
                    .size(width = 6.dp, height = 16.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (i < filled) color else empty),
            )
        }
    }
}

/** Overall budget ring with centred content. */
@Composable
fun BudgetRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    strokeWidth: Dp = 10.dp,
    color: Color = TallyTheme.colors.accent,
    track: Color = TallyTheme.colors.onInverseSurface.copy(alpha = 0.14f),
    center: @Composable () -> Unit = {},
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = strokeWidth.toPx()
            val inset = w / 2
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            drawArc(
                color,
                -90f,
                360f * progress.coerceIn(0f, 1f),
                false,
                Offset(inset, inset),
                arcSize,
                style = Stroke(w, cap = StrokeCap.Round),
            )
        }
        center()
    }
}

/** One day in [TallyBarChart]: your own spend and what you fronted for friends. */
data class DayBar(val own: Float, val fronted: Float = 0f)

/**
 * Home hero chart: one bar per day of the month. Past days stack your share with the
 * lilac "fronted for friends" part on top; today is lime; future days are faint stubs.
 * Designed to sit on [com.notjedi.tally.core.designsystem.theme.TallyColors.inverseSurface].
 */
@Composable
fun TallyBarChart(
    days: List<DayBar>,
    daysInPeriod: Int,
    modifier: Modifier = Modifier,
    height: Dp = 76.dp,
    ownColor: Color = TallyTheme.colors.onInverseSurface.copy(alpha = 0.85f),
    todayColor: Color = TallyTheme.colors.accent,
    frontedColor: Color = TallyTheme.colors.split,
    futureColor: Color = TallyTheme.colors.onInverseSurface.copy(alpha = 0.18f),
) {
    Canvas(modifier.fillMaxWidth().height(height)) {
        val gap = 4.dp.toPx()
        val n = daysInPeriod.coerceAtLeast(1)
        val barW = (size.width - gap * (n - 1)) / n
        val max = days.maxOfOrNull { it.own + it.fronted }?.takeIf { it > 0f } ?: 1f
        val stack = 2.dp.toPx()
        val r = CornerRadius(2.dp.toPx())
        val usable = size.height - stack
        for (i in 0 until n) {
            val x = i * (barW + gap)
            val d = days.getOrNull(i)
            if (d == null) {
                val h = 4.dp.toPx()
                drawRoundRect(futureColor, Offset(x, size.height - h), Size(barW, h), r)
                continue
            }
            val ownH = (d.own / max * usable).coerceAtLeast(2.dp.toPx())
            val isToday = i == days.lastIndex
            drawRoundRect(if (isToday) todayColor else ownColor, Offset(x, size.height - ownH), Size(barW, ownH), r)
            if (d.fronted > 0f) {
                val fh = d.fronted / max * usable
                drawRoundRect(frontedColor, Offset(x, size.height - ownH - stack - fh), Size(barW, fh), r)
            }
        }
    }
}
