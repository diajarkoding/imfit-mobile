package com.diajarkoding.imfit.data.repository

import com.diajarkoding.imfit.domain.model.*
import com.diajarkoding.imfit.presentation.ui.workout.workoutMeasurements
import org.junit.Assert.assertEquals
import org.junit.Test

/** T38 / A-16 / A-25: active statistics derive only from completed sets; Undo removes the contribution at once. */
class ActiveSessionStatisticsTest {
    private val boot = 7
    private val setId = "00000000-0000-4000-8000-000000000001"
    private val bench = Exercise("bench", "Bench Press", MuscleCategory.CHEST, "d",
        defaultTrackingType = TrackingType.WEIGHT_REPS, modality = ExerciseModality.STRENGTH)

    private fun session(): WorkoutSession {
        val target = SetTarget("r1", 1, weightKg = 40.0, reps = 10, restSeconds = 60)
        val defaults = ExerciseInputDefaults(1, 0, TrackingType.WEIGHT_REPS.name, schemaVersion = 3,
            setTargets = listOf(target), modality = ExerciseModality.STRENGTH)
        val set = WorkoutSet(1, weightKg = 40.0, reps = 10, id = setId, targetRowId = "r1", measurementVersion = 3)
        return WorkoutSession("s1", "routine", "W", 0L,
            listOf(ExerciseLog(bench, listOf(set), inputDefaults = defaults, trackingType = TrackingType.WEIGHT_REPS,
                modality = ExerciseModality.STRENGTH, measurementVersion = 3)),
            schemaVersion = 3, templateRevision = 1).ensureRuntime(0, boot, 0L)
    }

    private fun WorkoutSession.stats() = workoutMeasurements(exerciseLogs)
    private fun WorkoutSession.completed() = exerciseLogs.sumOf { log -> log.sets.count { it.isCompleted } }

    @Test fun draftDoesNotCountUntilCompleted() {
        val s = session()
        assertEquals(0, s.completed())
        assertEquals(0.0, s.stats().externalVolume, 0.0)
        assertEquals(0, s.stats().repetitions)
    }

    @Test fun completeUndoEditCompleteMovesStatisticsOneZeroOneAndRecomputesVolume() {
        val done = (session().completeSet("bench", setId, 10_000, boot) as SetCompletionResult.Completed).session
        assertEquals(1, done.completed())
        assertEquals(400.0, done.stats().externalVolume, 0.0)
        assertEquals(10, done.stats().repetitions)

        val undone = (done.undoSet("bench", setId) as SetUndoResult.Undone).session
        assertEquals(0, undone.completed())
        assertEquals(0.0, undone.stats().externalVolume, 0.0)
        assertEquals(0, undone.stats().repetitions)

        val edited = undone.copy(exerciseLogs = undone.exerciseLogs.map { log ->
            log.copy(sets = log.sets.map { it.copy(weightKg = 45.0, reps = 8) })
        })
        val again = (edited.completeSet("bench", setId, 20_000, boot) as SetCompletionResult.Completed).session
        assertEquals(1, again.completed())
        assertEquals(360.0, again.stats().externalVolume, 0.0)
        assertEquals(8, again.stats().repetitions)
        // Target configuration is untouched by result edits.
        assertEquals(40.0, again.exerciseLogs[0].inputDefaults!!.setTargets!![0].weightKg!!, 0.0)
    }

    @Test fun doubleCompleteDoesNotDuplicateTheContribution() {
        val done = (session().completeSet("bench", setId, 10_000, boot) as SetCompletionResult.Completed).session
        assertEquals(SetCompletionResult.AlreadyCompleted, done.completeSet("bench", setId, 11_000, boot))
        assertEquals(400.0, done.stats().externalVolume, 0.0)
    }
}
