package com.notjedi.tally.core.designsystem.component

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.designsystem.icon.TallyIcons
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
                if (i == selectedIndex) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(c.background)
                            .clickable { onSelect(i) }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(item.icon, null, Modifier.size(19.dp), tint = c.content)
                        Text(item.label, style = TallyTheme.typography.labelSmall.copy(fontSize = TallyTheme.typography.body.fontSize * 0.93f), color = c.content)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .clickable { onSelect(i) }
                            .alpha(0.6f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(item.icon, item.label, Modifier.size(21.dp), tint = c.onInverseSurface)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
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
