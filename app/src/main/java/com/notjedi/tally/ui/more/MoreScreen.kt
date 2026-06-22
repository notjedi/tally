package com.notjedi.tally.ui.more

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.LazyColumn

/**
 * Route composable — no ViewModel needed; this is pure navigation.
 */
@Composable
fun MoreRoute(
    onCategories: () -> Unit,
    onTags: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    MoreScreen(
        onCategories = onCategories,
        onTags = onTags,
        onSettings = onSettings,
        onAbout = onAbout,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    onCategories: () -> Unit,
    onTags: () -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text("More") })
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = innerPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                MoreRow(
                    label = "Categories",
                    icon = { Icon(Icons.Default.Category, contentDescription = null) },
                    onClick = onCategories,
                )
            }
            item {
                MoreRow(
                    label = "Tags",
                    icon = { Icon(Icons.AutoMirrored.Filled.Label, contentDescription = null) },
                    onClick = onTags,
                )
            }
            item {
                MoreRow(
                    label = "Settings",
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    onClick = onSettings,
                )
            }
            item {
                MoreRow(
                    label = "About",
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    onClick = onAbout,
                )
            }
            item {
                // Export stub — disabled, greyed out
                ListItem(
                    headlineContent = {
                        Text(
                            text = "Export",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Default.FileDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                    },
                    trailingContent = {
                        Text(
                            text = "Soon",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }
        }
    }
}

@Composable
private fun MoreRow(
    label: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = icon,
        trailingContent = {
            Icon(Icons.Default.ChevronRight, contentDescription = null)
        },
        modifier = Modifier
            .clickable(onClick = onClick)
            .semantics { role = Role.Button },
    )
}
