package com.diajarkoding.imfit.presentation.ui.progress

import com.diajarkoding.imfit.core.config.ReadPolicy
import com.diajarkoding.imfit.data.sync.RemoteWorkoutRefresher
import com.diajarkoding.imfit.domain.model.HomeRemoteReadResult
import com.diajarkoding.imfit.domain.model.WorkoutLog
import com.diajarkoding.imfit.domain.model.WorkoutSession
import com.diajarkoding.imfit.domain.model.WorkoutTemplate
import com.diajarkoding.imfit.domain.repository.WorkoutRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ProgressHistoryLoaderTest {

    private val log = WorkoutLog("log1", "u1", "Push Day", 1000L, 1000L, 61000L, 500f, emptyList())

    @Test
    fun serverFirstRefreshFailureRequiresConnectionAndNeverReadsRoom() = runBlocking {
        val repo = FakeWorkoutRepository(listOf(log))
        val refresher = FakeRefresher(Result.failure(IOException("offline")))
        val loader = ProgressHistoryLoader(repo, refresher, ReadPolicy.ServerFirst)

        val emissions = loader.load("u1").toList()

        assertEquals(listOf(ProgressHistoryLoad.Loading, ProgressHistoryLoad.RequiresConnection), emissions)
        assertEquals(listOf("u1"), refresher.calls)
        assertEquals(0, repo.observeCalls)

        val state = emissions.fold(ProgressState(workoutLogsByDate = mapOf(java.time.LocalDate.MIN to listOf(log)))) { s, e ->
            s.reduce(e, null)
        }
        assertTrue(state.requiresConnection)
        assertFalse(state.isLoading)
        assertTrue(state.workoutLogsByDate.isEmpty())
        assertTrue(state.workoutDates.isEmpty())
    }

    @Test
    fun serverFirstRefreshSuccessRendersRoomCache() = runBlocking {
        val repo = FakeWorkoutRepository(listOf(log))
        val refresher = FakeRefresher(Result.success(Unit))
        val loader = ProgressHistoryLoader(repo, refresher, ReadPolicy.ServerFirst)

        val emissions = loader.load("u1").toList()

        assertEquals(listOf(ProgressHistoryLoad.Loading, ProgressHistoryLoad.Loaded(listOf(log))), emissions)
        assertEquals(listOf("u1"), refresher.calls)
        val state = emissions.fold(ProgressState()) { s, e -> s.reduce(e, null) }
        assertFalse(state.requiresConnection)
        assertFalse(state.isLoading)
        assertEquals(listOf(log), state.workoutLogsByDate.values.flatten())
    }

    @Test
    fun localFirstPolicyKeepsLegacyRoomBehaviorWithoutServerRefresh() = runBlocking {
        val repo = FakeWorkoutRepository(listOf(log))
        val refresher = FakeRefresher(Result.failure(IOException("must not be called")))
        val loader = ProgressHistoryLoader(repo, refresher, ReadPolicy.LocalFirst)

        val emissions = loader.load("u1").toList()

        assertEquals(listOf(ProgressHistoryLoad.Loaded(listOf(log))), emissions)
        assertTrue(refresher.calls.isEmpty())
        val state = emissions.fold(ProgressState()) { s, e -> s.reduce(e, null) }
        assertFalse(state.requiresConnection)
        assertEquals(1, state.workoutDates.size)
    }

    @Test
    fun retryAfterFailureClearsRequiresConnection() {
        val failed = ProgressState().reduce(ProgressHistoryLoad.RequiresConnection, null)
        val retrying = failed.reduce(ProgressHistoryLoad.Loading, null)
        assertTrue(retrying.isLoading)
        assertFalse(retrying.requiresConnection)
    }
}

private class FakeRefresher(private val result: Result<Unit>) : RemoteWorkoutRefresher {
    val calls = mutableListOf<String>()
    override suspend fun refreshWorkoutLogsFromServer(userId: String): Result<Unit> {
        calls += userId
        return result
    }
}

private class FakeWorkoutRepository(private val logs: List<WorkoutLog>) : WorkoutRepository {
    var observeCalls = 0
    override fun observeWorkoutLogs(userId: String): Flow<List<WorkoutLog>> {
        observeCalls++
        return flowOf(logs)
    }
    override suspend fun fetchRemoteLastWorkoutLog(userId: String): HomeRemoteReadResult<WorkoutLog?> =
        HomeRemoteReadResult.RemotePrimary(logs.lastOrNull())
    override suspend fun startWorkout(template: WorkoutTemplate): WorkoutSession = throw UnsupportedOperationException()
    override suspend fun getActiveSession(): WorkoutSession? = null
    override suspend fun updateActiveSession(session: WorkoutSession) = Unit
    override suspend fun finishWorkout(): WorkoutLog? = null
    override suspend fun cancelWorkout() = Unit
    override suspend fun updateSessionRestOverride(seconds: Int) = Unit
    override suspend fun getSessionRestOverride(): Int? = null
    override suspend fun getWorkoutLogs(userId: String): List<WorkoutLog> = logs
    override suspend fun getWorkoutLogById(logId: String): WorkoutLog? = logs.firstOrNull { it.id == logId }
    override suspend fun getLastWorkoutLog(userId: String): WorkoutLog? = logs.lastOrNull()
}
