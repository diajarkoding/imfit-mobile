package com.diajarkoding.imfit.presentation.ui.exercise

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.imfit.data.repository.ExerciseCatalogMemoryCache
import com.diajarkoding.imfit.domain.model.Exercise
import com.diajarkoding.imfit.domain.model.MuscleCategory
import com.diajarkoding.imfit.domain.repository.ExerciseCatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExerciseBrowserState(
    val exercisesByCategory: Map<MuscleCategory, List<Exercise>> = emptyMap(),
    val isLoading: Boolean = false,
    val query: String = "",
    val results: List<Exercise> = emptyList(),
    val hasError: Boolean = false
)

@HiltViewModel
class ExerciseBrowserViewModel @Inject constructor(
    private val catalog: ExerciseCatalogRepository,
    private val cache: ExerciseCatalogMemoryCache
) : ViewModel() {

    private val _state = MutableStateFlow(ExerciseBrowserState(isLoading = true))
    val state = _state.asStateFlow()
    private var loadJob: Job? = null
    private var category: ExerciseCategory? = null
    private var records: List<Exercise> = emptyList()

    fun load(category: ExerciseCategory) {
        val changed = this.category != category
        this.category = category
        val categoryId = category.databaseId
        val cached = cache.get(categoryId)
        if (changed) {
            loadJob?.cancel()
            if (cached != null) publish(cached) else showLoading()
        }
        if (cached != null && cache.isFresh(categoryId)) return
        if (loadJob?.isActive == true) return
        fetch(category)
    }

    fun retry() {
        val current = category ?: return
        if (cache.get(current.databaseId) == null) showLoading()
        loadJob?.cancel()
        fetch(current)
    }

    fun setQuery(query: String) {
        _state.update { it.copy(query = query).withResults(records) }
    }

    private fun fetch(category: ExerciseCategory) {
        val categoryId = category.databaseId
        loadJob = viewModelScope.launch {
            try {
                val rows = fetchAll(categoryId)
                cache.put(categoryId, rows)
                if (this@ExerciseBrowserViewModel.category == category) publish(rows)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (cache.get(categoryId) == null && this@ExerciseBrowserViewModel.category == category) {
                    _state.update { it.copy(isLoading = false, hasError = true) }
                }
            }
        }
    }

    private suspend fun fetchAll(categoryId: Int?): List<Exercise> {
        val rows = ArrayList<Exercise>()
        val visited = HashSet<String>()
        var cursor: String? = null
        repeat(MAX_PAGES) {
            val page = catalog.fetchCatalogPage(categoryId = categoryId, cursor = cursor, limit = PAGE_SIZE).getOrThrow()
            rows.addAll(page.exercises)
            if (!page.hasMore) return rows.distinctBy { it.id }
            val next = page.nextCursor
            check(!next.isNullOrBlank() && visited.add(next)) { "Invalid catalog cursor" }
            cursor = next
        }
        error("Catalog exceeds the page limit")
    }

    private fun showLoading() {
        records = emptyList()
        _state.update { it.copy(results = emptyList(), exercisesByCategory = emptyMap(), isLoading = true, hasError = false) }
    }

    private fun publish(rows: List<Exercise>) {
        records = rows
        _state.update { it.withResults(rows) }
    }

    private fun ExerciseBrowserState.withResults(rows: List<Exercise>): ExerciseBrowserState {
        val needle = query.trim()
        val filtered = rows.filter { needle.isEmpty() || it.name.contains(needle, ignoreCase = true) }.sortedBy { it.id }
        return copy(
            results = filtered,
            exercisesByCategory = filtered.groupBy { it.muscleCategory },
            isLoading = false,
            hasError = false
        )
    }

    private companion object {
        const val PAGE_SIZE = 50
        const val MAX_PAGES = 40
    }
}
