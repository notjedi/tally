package com.notjedi.tally.ui.tags

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.db.entity.TagEntity
import com.notjedi.tally.core.repository.TagRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TagsViewModel @Inject constructor(
    private val tagRepo: TagRepository,
) : ViewModel() {

    val state: StateFlow<TagsUiState> = tagRepo.observeAll()
        .map { tags -> TagsUiState(tags = tags) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TagsUiState(),
        )

    fun onEvent(event: TagsEvent) {
        when (event) {
            is TagsEvent.Add -> {
                viewModelScope.launch {
                    tagRepo.upsert(TagEntity(name = event.name, color = event.color))
                }
            }

            is TagsEvent.Edit -> {
                viewModelScope.launch {
                    tagRepo.upsert(event.tag)
                }
            }
        }
    }
}
