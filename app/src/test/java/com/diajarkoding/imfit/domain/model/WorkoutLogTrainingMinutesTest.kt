package com.diajarkoding.imfit.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutLogTrainingMinutesTest {
    private fun log(version: Int?, active: Long?) = WorkoutLog(
        id = "w", userId = "u", templateName = "t", date = 0L,
        startTime = 0L, endTime = 60 * 60_000L, totalVolume = 0f, exerciseLogs = emptyList(),
        measurementVersion = version, activeElapsedMs = active
    )

    @Test fun v3UsesActiveTimeExcludingPause() = assertEquals(45, log(3, 45 * 60_000L).trainingMinutes)
    @Test fun legacyUsesGrossDuration() = assertEquals(60, log(null, null).trainingMinutes)
    @Test fun v3WithoutActiveTimeFallsBackToGross() = assertEquals(60, log(3, null).trainingMinutes)
    @Test fun nonV3IgnoresActiveTime() = assertEquals(60, log(2, 10 * 60_000L).trainingMinutes)
}
