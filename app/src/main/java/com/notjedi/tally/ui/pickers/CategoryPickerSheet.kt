package com.notjedi.tally.ui.pickers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.db.entity.CategoryEntity

/**
 * A stateless bottom sheet for picking a category (2-level drill-down).
 *
 * Shows top-level categories first. Tapping a parent drills into its children.
 * Tapping a child fires [onPick(childId)]. "Uncategorized" option fires [onPick(null)].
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
            // Header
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
                    Text(text = parent.name)
                }
            } else {
                Text(
                    text = "Select category",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            HorizontalDivider()

            LazyColumn {
                // "Uncategorized" at top (only when at root level)
                if (parent == null) {
                    item {
                        Text(
                            text = "Uncategorized",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(null) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                }

                val items = if (parent == null) topLevel else childrenOf(parent.id)
                items(items, key = { it.id }) { category ->
                    val children = if (parent == null) childrenOf(category.id) else emptyList()
                    val hasChildren = children.isNotEmpty()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (parent == null && hasChildren) {
                                    // drill into children
                                    selectedParent = category
                                } else {
                                    // leaf category — pick it
                                    onPick(category.id)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text(text = category.name, modifier = Modifier.weight(1f))
                        if (parent == null && hasChildren) {
                            Spacer(Modifier.width(8.dp))
                            Text(text = "›")
                        }
                    }
                }
            }
        }
    }
}
