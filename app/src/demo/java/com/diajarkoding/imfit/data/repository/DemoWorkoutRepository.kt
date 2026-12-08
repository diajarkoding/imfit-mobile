package com.diajarkoding.imfit.data.repository

import com.diajarkoding.imfit.data.local.FakeWorkoutDataSource
import com.diajarkoding.imfit.domain.model.MAX_REST_SECONDS
import com.diajarkoding.imfit.domain.model.MIN_REST_SECONDS
import com.diajarkoding.imfit.domain.model.SetMeasurement
import com.diajarkoding.imfit.domain.model.HomeRemoteReadResult
import com.diajarkoding.imfit.domain.model.ExerciseInputDefaults
import com.diajarkoding.imfit.domain.model.inputDefaults
import com.diajarkoding.imfit.domain.model.WorkoutLog
import com.diajarkoding.imfit.domain.model.WorkoutSession
import com.diajarkoding.imfit.domain.model.WorkoutTemplate
import com.diajarkoding.imfit.domain.model.validateActiveSessionEdit
import com.diajarkoding.imfit.domain.repository.WorkoutRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

@Singleton
class DemoWorkoutRepository @Inject constructor(
    private val timerCleanup: com.diajarkoding.imfit.core.timer.TimerSessionCleanup?
) : WorkoutRepository {
    constructor() : this(null)
    private var sessionRestOverride: Int? = null
    private val historyRevision = MutableStateFlow(0L)
    private val sessionMutex = Mutex()
    private val lifecycleMutex = Mutex()
    private val terminalSessions = ConcurrentHashMap.newKeySet<String>()
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    override fun observeWorkoutLogs(userId: String) = historyRevision.map { getWorkoutLogs(userId) }.distinctUntilChanged()
    override fun observeLastWorkoutLog(userId: String) = historyRevision.map { getLastWorkoutLog(userId) }.distinctUntilChanged()
    override fun observeWorkoutLogSyncStatus(logId: String) =
        kotlinx.coroutines.flow.flowOf(com.diajarkoding.imfit.domain.model.WorkoutLogSyncStatus.SYNCED)

    override fun observeWorkoutLog(logId: String) = historyRevision.map { getWorkoutLogById(logId) }.distinctUntilChanged()
    override suspend fun fetchRemoteLastWorkoutLog(userId: String): HomeRemoteReadResult<WorkoutLog?> =
        HomeRemoteReadResult.RemotePrimary(getLastWorkoutLog(userId))

    override suspend fun startWorkout(template: WorkoutTemplate): WorkoutSession = lifecycleMutex.withLock {
        getActiveSession()?.let { return@withLock it }
        timerCleanup?.stop("SESSION_REPLACED")
        sessionRestOverride = null
        sessionMutex.withLock {
            val session = FakeWorkoutDataSource.startWorkout(template)
            val prefilled = session.copy(exerciseLogs = session.exerciseLogs.map { log ->
                val config = template.exercises.first { it.id == log.exercise.id }.inputDefaults()
                val previous = getPrefillForExercise(log.exercise.id, template.userId, config)
                log.copy(inputDefaults = config, sets = log.sets.map { set ->
                    previous[set.setNumber]?.let { measurement ->
                        set.copy(weightKg = measurement.weightKg ?: 0.0, reps = measurement.reps ?: 0,
                            durationSeconds = measurement.durationSeconds, distanceMeters = measurement.distanceMeters,
                            additionalWeight = measurement.additionalWeight, assistanceWeight = measurement.assistanceWeight,
                            isCompleted = false)
                    } ?: set
                })
            })
            FakeWorkoutDataSource.updateActiveSession(prefilled)
            prefilled
        }
    }

    override suspend fun getActiveSession(): WorkoutSession? =
        sessionMutex.withLock { FakeWorkoutDataSource.getActiveSession()?.takeUnless { it.id in terminalSessions } }

    override suspend fun updateActiveSession(session: WorkoutSession) {
        mutateActiveSession(session.id) { session }
    }

    override suspend fun mutateActiveSession(sessionId: String, transform: (WorkoutSession) -> WorkoutSession): WorkoutSession? = sessionMutex.withLock {
        val current = FakeWorkoutDataSource.getActiveSession()?.takeIf { it.id == sessionId && it.id !in terminalSessions } ?: return@withLock null
        val next = transform(current)
        validateActiveSessionEdit(current, next)
        if (sessionId in terminalSessions) return@withLock null
        FakeWorkoutDataSource.updateActiveSession(next)
        next
    }

    override suspend fun finishWorkout(): WorkoutLog? = lifecycleMutex.withLock {
        val current = sessionMutex.withLock {
            FakeWorkoutDataSource.getActiveSession()
        } ?: return@withLock null

        val hasAnyCompleted = current.exerciseLogs.any { log -> log.sets.any { it.isCompleted } }
        if (!hasAnyCompleted) return@withLock null

        timerCleanup?.stop("WORKOUT_FINISHED")
        val workoutLog = sessionMutex.withLock {
            if (!terminalSessions.add(current.id)) return@withLock null
            FakeWorkoutDataSource.finishWorkout()
        }
        sessionRestOverride = null
        if (workoutLog != null) historyRevision.value++
        workoutLog
    }

    override suspend fun cancelWorkout() {
        val current = getActiveSession() ?: return
        terminalSessions.add(current.id)
        cancelSession(current.id)
    }

    override fun requestCancelSession(sessionId: String) {
        if (!terminalSessions.add(sessionId)) return
        cleanupScope.launch { cancelSession(sessionId) }
    }

    private suspend fun cancelSession(sessionId: String) = lifecycleMutex.withLock {
        val owned = sessionMutex.withLock {
            val current = FakeWorkoutDataSource.getActiveSession()
            if (current?.id == sessionId) {
                FakeWorkoutDataSource.cancelWorkout()
                sessionRestOverride = null
            }
            current == null || current.id == sessionId
        }
        if (owned && timerCleanup != null) withContext(Dispatchers.Main.immediate) { timerCleanup.stop("WORKOUT_CANCELLED") }
    }

    override suspend fun updateSessionRestOverride(seconds: Int) {
        require(seconds in MIN_REST_SECONDS..MAX_REST_SECONDS) { "Rest duration must be between 1 and 600 seconds" }
        sessionRestOverride = seconds
    }

    override suspend fun getSessionRestOverride(): Int? = sessionRestOverride

    override suspend fun getWorkoutLogs(userId: String): List<WorkoutLog> =
        FakeWorkoutDataSource.getWorkoutLogs(userId)

    override suspend fun deleteWorkoutLog(logId: String) {
        if (FakeWorkoutDataSource.deleteWorkoutLog(logId)) historyRevision.value++
    }

    override suspend fun getWorkoutLogById(logId: String): WorkoutLog? =
        FakeWorkoutDataSource.getWorkoutLogById(logId)

    override suspend fun getLastWorkoutLog(userId: String): WorkoutLog? =
        FakeWorkoutDataSource.getLastWorkoutLog(userId)


    override suspend fun getPrefillForExercise(exerciseId: String, userId: String,
        defaults: ExerciseInputDefaults): Map<Int, SetMeasurement> {
        val log = FakeWorkoutDataSource.getWorkoutLogs(userId).sortedByDescending { it.endTime }
            .asSequence().mapNotNull { workout -> workout.exerciseLogs.firstOrNull {
                it.exercise.id == exerciseId && it.sets.any { set -> set.isCompleted }
            } }.firstOrNull() ?: return emptyMap()
        if (log.inputDefaults != defaults || log.trackingType.name != defaults.trackingType || log.metricQuality != "VERIFIED") return emptyMap()
        return log.sets.filter { it.isCompleted }.associate { it.setNumber to it.measurement }
    }
}
