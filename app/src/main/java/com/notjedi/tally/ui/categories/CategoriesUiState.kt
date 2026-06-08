package com.notjedi.tally.ui.categories

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.model.CategoryKind

@Immutable
data class CategoryNodeUi(
    val category: CategoryEntity,
    val children: List<CategoryEntity>,
)

@Immutable
data class CategoriesUiState(
    val nodes: List<CategoryNodeUi> = emptyList(),
    val error: String? = null,
)

sealed interface CategoriesEvent {
    data class Add(
        val name: String,
        val kind: CategoryKind,
        val parentId: Long?,
        val color: Int,
    ) : CategoriesEvent

    data class Edit(val category: CategoryEntity) : CategoriesEvent
    data class Archive(val id: Long) : CategoriesEvent
    data object DismissError : CategoriesEvent
}
