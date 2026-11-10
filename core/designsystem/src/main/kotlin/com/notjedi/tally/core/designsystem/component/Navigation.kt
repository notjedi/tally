package com.notjedi.tally.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.motion.SharedKeys
import com.notjedi.tally.core.designsystem.motion.TallyMotion
import com.notjedi.tally.core.designsystem.motion.containerTransform
import com.notjedi.tally.core.designsystem.theme.TallyShapes
import com.notjedi.tally.core.designsystem.theme.TallyTheme

data class TallyNavItem(val label: String, val icon: ImageVector)

val DefaultNavItems = listOf(
    TallyNavItem("Home", TallyIcons.Home),
    TallyNavItem("Activity", TallyIcons.Activity),
    TallyNavItem("Splits", TallyIcons.Users),
    TallyNavItem("Insights", TallyIcons.Insights),
)

/**
 * Floating ink pill navigation + separate lime add button.
 * The selected item expands into a labelled pill; others are icon-only.
 */
@Composable
fun TallyBottomBar(
    items: List<TallyNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = TallyTheme.colors
    val shadowColor = Color.Black.copy(alpha = 0.3f)
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .shadow(18.dp, TallyShapes.Bar, ambientColor = shadowColor, spotColor = shadowColor)
                .clip(TallyShapes.Bar)
                .background(c.inverseSurface)
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, item ->
                NavItem(item, selected = i == selectedIndex, onClick = { onSelect(i) })
            }
        }
        Box(
            modifier = Modifier
                .containerTransform(SharedKeys.ADD, CircleShape)
                .size(64.dp)
                .shadow(14.dp, CircleShape, ambientColor = shadowColor, spotColor = shadowColor)
                .clip(CircleShape)
                .background(c.accent)
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center,
        ) {
            Icon(TallyIcons.Plus, "Add transaction", Modifier.size(26.dp), tint = c.onAccent)
        }
    }
}

/**
 * One nav item. The light pill and its label slide between items on a spring: the old pill
 * shrinks back to an icon while the new one grows its label.
 */
@Composable
private fun NavItem(item: TallyNavItem, selected: Boolean, onClick: () -> Unit) {
    val c = TallyTheme.colors
    val pill by animateColorAsState(if (selected) c.background else c.background.copy(alpha = 0f), TallyMotion.touch(), label = "pill")
    val tint by animateColorAsState(if (selected) c.content else c.onInverseSurface.copy(alpha = 0.6f), TallyMotion.touch(), label = "tint")
    // Unselected: a 46dp circle around a 21dp icon. Selected: a 41dp pill, 19dp icon, 16dp sides.
    val height by animateDpAsState(if (selected) 41.dp else 46.dp, TallyMotion.touch(), label = "height")
    val icon by animateDpAsState(if (selected) 19.dp else 21.dp, TallyMotion.touch(), label = "icon")
    val padding by animateDpAsState(if (selected) 16.dp else 12.5.dp, TallyMotion.touch(), label = "padding")
    Row(
        modifier = Modifier
            .height(height)
            .clip(RoundedCornerShape(24.dp))
            .background(pill)
            .clickable(onClick = onClick)
            .padding(horizontal = padding)
            .animateContentSize(TallyMotion.touch()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(item.icon, if (selected) null else item.label, Modifier.size(icon), tint = tint)
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(TallyMotion.touch()) + expandHorizontally(TallyMotion.touch()),
            exit = fadeOut(TallyMotion.touch()) + shrinkHorizontally(TallyMotion.touch()),
        ) {
            Text(
                item.label,
                style = TallyTheme.typography.labelSmall.copy(fontSize = TallyTheme.typography.body.fontSize * 0.93f),
                color = c.content,
                maxLines = 1,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
