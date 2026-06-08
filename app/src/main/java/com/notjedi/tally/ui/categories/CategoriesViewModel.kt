package com.notjedi.tally.ui.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.notjedi.tally.core.db.entity.CategoryEntity
import com.notjedi.tally.core.domain.SaveResult
import com.notjedi.tally.core.domain.ValidationError
import com.notjedi.tally.core.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoriesViewModel @Inject constructor(
    private val categoryRepo: CategoryRepository,
) : ViewModel() {

    private val _error = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<CategoriesUiState> = combine(
        categoryRepo.observeTopLevel().flatMapLatest { parents ->
            if (parents.isEmpty()) {
                kotlinx.coroutines.flow.flowOf(emptyList())
            } else {
                combine(parents.map { parent ->
                    categoryRepo.observeChildren(parent.id).map { children ->
                        CategoryNodeUi(category = parent, children = children)
                    }
                }) { nodes -> nodes.toList() }
            }
        },
        _error,
    ) { nodes, error ->
        CategoriesUiState(nodes = nodes, error = error)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CategoriesUiState(),
    )

    fun onEvent(event: CategoriesEvent) {
        when (event) {
            is CategoriesEvent.Add -> {
                viewModelScope.launch {
                    val category = CategoryEntity(
                        name = event.name,
                        kind = event.kind,
                        parentId = event.parentId,
                        color = event.color,
                    )
                    val result = categoryRepo.upsert(category)
                    if (result is SaveResult.Invalid) {
                        val msg = result.errors.joinToString { errorMessage(it) }
                        _error.update { msg }
                    }
                }
            }

            is CategoriesEvent.Edit -> {
                viewModelScope.launch {
                    val result = categoryRepo.upsert(event.category)
                    if (result is SaveResult.Invalid) {
                        val msg = result.errors.joinToString { errorMessage(it) }
                        _error.update { msg }
                    }
                }
            }

            is CategoriesEvent.Archive -> {
                viewModelScope.launch {
                    categoryRepo.setArchived(event.id, true)
                }
            }

            is CategoriesEvent.DismissError -> _error.update { null }
        }
    }

    private fun errorMessage(error: ValidationError): String = when (error) {
        ValidationError.CategoryTooDeep -> "Categories can only be 2 levels deep"
        else -> error.toString()
    }
}
