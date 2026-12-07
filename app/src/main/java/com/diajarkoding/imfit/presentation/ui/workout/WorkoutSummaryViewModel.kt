package com.diajarkoding.imfit.presentation.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.imfit.domain.model.WorkoutLog
import com.diajarkoding.imfit.domain.model.WorkoutLogSyncStatus
import kotlinx.coroutines.flow.combine
import com.diajarkoding.imfit.domain.repository.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

data class WorkoutSummaryState(
    val workoutLog: WorkoutLog? = null,
    val isLoading: Boolean = true,
    val syncStatus: WorkoutLogSyncStatus? = null
)

@HiltViewModel
class WorkoutSummaryViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository
) : ViewModel() {

    private val _state = MutableStateFlow(WorkoutSummaryState())
    val state = _state.asStateFlow()
    private var observeJob: Job? = null

    fun loadWorkoutLog(workoutLogId: String) {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            try {
                combine(
                    workoutRepository.observeWorkoutLog(workoutLogId),
                    workoutRepository.observeWorkoutLogSyncStatus(workoutLogId)
                ) { log, sync -> log to sync }.collect { (log, sync) ->
                    _state.update { it.copy(workoutLog = log, syncStatus = sync, isLoading = false) }
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { _state.update { it.copy(isLoading = false) } }
        }
    }
}
