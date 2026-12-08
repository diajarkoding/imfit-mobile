package com.diajarkoding.imfit.presentation.ui.progress

import com.diajarkoding.imfit.core.config.ReadPolicy
import com.diajarkoding.imfit.data.sync.RemoteWorkoutRefresher
import com.diajarkoding.imfit.domain.model.WorkoutLog
import com.diajarkoding.imfit.domain.repository.WorkoutRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

sealed interface ProgressHistoryLoad {
    data object Loading : ProgressHistoryLoad
    /** Server-first refresh failed; stale local history must not be rendered. */
    data object RequiresConnection : ProgressHistoryLoad
    data class Loaded(val logs: List<WorkoutLog>) : ProgressHistoryLoad
}

/**
 * Decides where Progress history comes from.
 * - Local-first (policy off): observe Room directly (previous behavior).
 * - Server-first: refresh Room from the server first; on failure emit [ProgressHistoryLoad.RequiresConnection]
 *   and stop; on success observe Room, which is now the cache just filled from the server
 *   (plus local sessions still pending upload).
 */
private const val HISTORY_SETTLE_MS = 200L

@OptIn(FlowPreview::class)
class ProgressHistoryLoader(
    private val workoutRepository: WorkoutRepository,
    private val refresher: RemoteWorkoutRefresher,
    private val readPolicy: ReadPolicy
) {
    fun load(userId: String): Flow<ProgressHistoryLoad> = flow {
        if (readPolicy.serverFirstReads) {
            emit(ProgressHistoryLoad.Loading)
            if (refresher.refreshWorkoutLogsFromServer(userId).isFailure) {
                emit(ProgressHistoryLoad.RequiresConnection)
                return@flow
            }
        }
        emitAll(workoutRepository.observeWorkoutLogs(userId).debounce(HISTORY_SETTLE_MS).map { ProgressHistoryLoad.Loaded(it) })
    }
}
