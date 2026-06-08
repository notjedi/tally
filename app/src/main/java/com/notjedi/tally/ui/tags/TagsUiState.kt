package com.notjedi.tally.ui.tags

import androidx.compose.runtime.Immutable
import com.notjedi.tally.core.db.entity.TagEntity

@Immutable
data class TagsUiState(
    val tags: List<TagEntity> = emptyList(),
)

sealed interface TagsEvent {
    data class Add(val name: String, val color: Int) : TagsEvent
    data class Edit(val tag: TagEntity) : TagsEvent
}
