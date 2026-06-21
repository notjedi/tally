package com.notjedi.tally.ui.pickers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.design.components.BrandLogo

/**
 * A stateless bottom sheet for picking a category, Cashew-style.
 *
 * Shows top-level categories as a grid of emoji tiles. Tapping a parent with children drills into
 * its children; tapping a leaf fires [onPick(childId)]. The "Uncategorized" tile fires [onPick(null)].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerSheet(
    topLevel: List<CategoryEntity>,
    childrenOf: (Long) -> List<CategoryEntity>,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // null = showing top level; non-null = drill into children of that parent
    var selectedParent by remember { mutableStateOf<CategoryEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(bottom = 16.dp)) {
            val parent = selectedParent
            if (parent != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 16.dp),
                ) {
                    IconButton(onClick = { selectedParent = null }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                    Text(text = parent.name, style = MaterialTheme.typography.titleMedium)
                }
            } else {
                Text(
                    text = "Select category",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            HorizontalDivider()

            val items = if (parent == null) topLevel else childrenOf(parent.id)
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 76.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // "Uncategorized" tile at root level only
                if (parent == null) {
                    item {
                        CategoryTile(
                            name = "Uncategorized",
                            emoji = "🏷️",
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = { onPick(null) },
                        )
                    }
                }

                items(items, key = { it.id }) { category ->
                    val hasChildren = parent == null && childrenOf(category.id).isNotEmpty()
                    CategoryTile(
                        name = category.name,
                        emoji = category.icon,
                        color = if (category.color != 0) Color(category.color)
                        else MaterialTheme.colorScheme.secondaryContainer,
                        onClick = {
                            if (hasChildren) selectedParent = category else onPick(category.id)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(
    name: String,
    emoji: String?,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandLogo(name = name, tint = color, emoji = emoji, size = 56.dp)
        androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
