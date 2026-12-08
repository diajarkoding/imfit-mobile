package com.diajarkoding.imfit.presentation.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diajarkoding.imfit.core.config.ReadPolicy
import com.diajarkoding.imfit.data.sync.RemoteWorkoutRefresher
import com.diajarkoding.imfit.domain.model.WorkoutLog
import com.diajarkoding.imfit.domain.repository.AuthRepository
import com.diajarkoding.imfit.domain.repository.WorkoutRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class ProgressState(
    val userName: String = "",
    val userEmail: String = "",
    val userBirthDate: String? = null,
    val userProfilePhotoUri: String? = null,
    val workoutDates: Set<LocalDate> = emptySet(),
    val workoutLogsByDate: Map<LocalDate, List<WorkoutLog>> = emptyMap(),
    val isLoading: Boolean = true,
    val hasLoaded: Boolean = false,
    val hasError: Boolean = false,
    /** Server-first read failed (offline/server error); no stale local history is shown. */
    val requiresConnection: Boolean = false
)

internal fun ProgressState.reduce(load: ProgressHistoryLoad, avatarUrl: String?): ProgressState = when (load) {
    ProgressHistoryLoad.Loading -> copy(isLoading = !hasLoaded, hasError = false, requiresConnection = false)
    ProgressHistoryLoad.RequiresConnection -> copy(
        workoutDates = emptySet(),
        workoutLogsByDate = emptyMap(),
        isLoading = false,
        hasLoaded = false,
        hasError = false,
        requiresConnection = true
    )
    is ProgressHistoryLoad.Loaded -> {
        val byDate = load.logs.distinctBy { it.id }.groupBy { log ->
            Instant.ofEpochMilli(log.startTime).atZone(ZoneId.systemDefault()).toLocalDate()
        }
        copy(
            userProfilePhotoUri = avatarUrl,
            workoutDates = byDate.keys,
            workoutLogsByDate = byDate,
            isLoading = false,
            hasLoaded = true,
            hasError = false,
            requiresConnection = false
        )
    }
}

@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository,
    private val authRepository: AuthRepository,
    refresher: RemoteWorkoutRefresher,
    readPolicy: ReadPolicy
) : ViewModel() {

    private val historyLoader = ProgressHistoryLoader(workoutRepository, refresher, readPolicy)

    private val _state = MutableStateFlow(ProgressState())
    val state: StateFlow<ProgressState> = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        observeProfile()
        loadData()
    }

    private fun observeProfile() {
        viewModelScope.launch {
            authRepository.userProfileState.collect { profile ->
                val current = profile.currentUser
                if (current != null) {
                    _state.update {
                        it.copy(
                            userName = current.name,
                            userEmail = current.email,
                            userBirthDate = current.birthDate,
                            userProfilePhotoUri = profile.resolvedAvatarUrl
                        )
                    }
                }
            }
        }
    }

    fun loadData() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = !it.hasLoaded, hasError = false, requiresConnection = false) }

            try {
                authRepository.refreshProfile(force = false)
                // Profile fields are kept fresh by observeProfile(); only an owner change restarts
                // history loading, so a profile re-emission does not trigger another server read.
                authRepository.userProfileState
                    .filter { !it.isProfileLoading }
                    .map { profile -> profile.currentUser?.takeIf { profile.hasRetainedSessionContext }?.id }
                    .distinctUntilChanged()
                    .collectLatest { userId ->
                        if (userId == null) {
                            _state.update {
                                it.copy(
                                    userName = "Guest",
                                    userEmail = "",
                                    userBirthDate = null,
                                    userProfilePhotoUri = null,
                                    workoutDates = emptySet(),
                                    workoutLogsByDate = emptyMap(),
                                    isLoading = false,
                                    requiresConnection = false
                                )
                            }
                            return@collectLatest
                        }
                        historyLoader.load(userId).collect(::applyHistoryLoad)
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, hasError = true) }
            }
        }
    }

    suspend fun deleteWorkoutLog(logId: String): Boolean = try {
        workoutRepository.deleteWorkoutLog(logId)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    /** Retry after a failed (server-first) load. */
    fun retry() = loadData()

    fun onSyncCompleted() {
        val current = _state.value
        if (current.requiresConnection || current.hasError) loadData()
    }

    private fun applyHistoryLoad(load: ProgressHistoryLoad) {
        _state.update { it.reduce(load, authRepository.userProfileState.value.resolvedAvatarUrl) }
    }

    fun logout(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.logout()
            onComplete()
        }
    }
}
