package com.notjedi.tally.design.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * A navigation item for [TallyScaffold]'s bottom navigation bar.
 *
 * [route] is the navigation route identifier — used for selection comparison and [TallyScaffold.onSelect] callback.
 */
@Immutable
data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

/**
 * Root scaffold composable for the tally app.
 *
 * Provides a bottom [NavigationBar] driven by [items] and an optional center FAB.
 * The FAB is rendered only when [showFab] is true (default: true) — callers should pass
 * `showFab = currentDestination?.hasRoute<Home>() == true` so the add-FAB shows only on Home.
 * The [content] lambda receives the scaffold's inner [PaddingValues].
 *
 * Stateless: selected item and callbacks are driven by the caller.
 */
@Composable
fun TallyScaffold(
    items: List<NavItem>,
    selectedRoute: String,
    onSelect: (String) -> Unit,
    onFab: () -> Unit,
    modifier: Modifier = Modifier,
    showFab: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        bottomBar = {
            NavigationBar {
                items.forEach { item ->
                    NavigationBarItem(
                        selected = item.route == selectedRoute,
                        onClick = { onSelect(item.route) },
                        icon = {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                            )
                        },
                        label = { Text(item.label) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (showFab) {
                FloatingActionButton(onClick = onFab) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add transaction",
                    )
                }
            }
        },
        content = content,
    )
}
