package com.diajarkoding.imfit.presentation.ui.workout

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.diajarkoding.imfit.R
import com.diajarkoding.imfit.domain.model.ExerciseLog
import com.diajarkoding.imfit.domain.model.TrackingType
import com.diajarkoding.imfit.domain.model.WorkoutLog
import com.diajarkoding.imfit.domain.model.WorkoutSet
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

sealed interface WorkoutSummaryPresentation {
    data object Loading : WorkoutSummaryPresentation
    data object Unavailable : WorkoutSummaryPresentation
    data class Content(val log: WorkoutLog) : WorkoutSummaryPresentation
}

internal fun workoutSummaryPresentation(
    log: WorkoutLog?,
    isLoading: Boolean
): WorkoutSummaryPresentation {
    return when {
        isLoading -> WorkoutSummaryPresentation.Loading
        log != null -> WorkoutSummaryPresentation.Content(log)
        else -> WorkoutSummaryPresentation.Unavailable
    }
}

internal fun formatSummaryDuration(durationMinutes: Int, locale: Locale): String {
    val isIndonesian = locale.language.equals("in", ignoreCase = true) || locale.language.equals("id", ignoreCase = true)
    val hours = durationMinutes / 60
    val minutes = durationMinutes % 60
    return if (isIndonesian) {
        if (hours > 0 && minutes > 0) {
            "$hours jam $minutes mnt"
        } else if (hours > 0) {
            "$hours jam"
        } else {
            "$minutes menit"
        }
    } else {
        if (hours > 0 && minutes > 0) {
            "${hours}h ${minutes}m"
        } else if (hours > 0) {
            "${hours}h"
        } else {
            "${minutes}m"
        }
    }
}

internal fun formatClock(totalSeconds: Int): String =
    String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)

/** Metrik kardio yang terisi pada satu set (kalori, jarak, kecepatan, incline, lap). */
@Composable
internal fun cardioSetMetricParts(set: WorkoutSet, locale: Locale, includeDistance: Boolean = true): List<String> {
    val parts = mutableListOf<String>()
    set.caloriesKcal?.takeIf { it > 0 }?.let { parts += stringResource(R.string.summary_metric_calories, formatSetWeight(it, locale)) }
    if (includeDistance) set.distanceMeters?.takeIf { it > 0 }?.let {
        parts += stringResource(R.string.summary_metric_distance, String.format(locale, "%.2f", it / 1000.0))
    }
    set.speedKph?.takeIf { it > 0 }?.let { parts += stringResource(R.string.summary_metric_speed, formatSetWeight(it, locale)) }
    set.inclinePercent?.takeIf { it > 0 }?.let { parts += stringResource(R.string.summary_metric_incline, formatSetWeight(it, locale)) }
    set.lapReps?.takeIf { it > 0 }?.let { parts += stringResource(R.string.summary_metric_laps, it) }
    return parts
}

/** Teks metrik di header kartu gerakan; dipakai Ringkasan Sesi dan Ringkasan Hari. */
@Composable
internal fun exerciseHeaderMetricText(log: ExerciseLog, locale: Locale): String {
    val m = workoutMeasurements(listOf(log))
    return when (log.trackingType) {
        TrackingType.WEIGHT_REPS ->
            stringResource(R.string.progress_volume_unit, formatSetWeight(m.externalVolume, locale))
        TrackingType.BODYWEIGHT_REPS ->
            if (m.additionalVolume > 0.0) "+" + stringResource(R.string.progress_volume_unit, formatSetWeight(m.additionalVolume, locale))
            else stringResource(R.string.progress_repetitions_unit, m.repetitions.toString())
        TrackingType.ASSISTED_REPS, TrackingType.REPS_ONLY ->
            stringResource(R.string.progress_repetitions_unit, m.repetitions.toString())
        TrackingType.DURATION, TrackingType.DISTANCE_DURATION -> {
            val done = log.sets.filter { it.isCompleted }
            val parts = mutableListOf(formatClock(log.totalDurationSeconds))
            val meters = done.sumOf { it.distanceMeters ?: 0.0 }
            if (meters > 0) parts += stringResource(R.string.summary_metric_distance, String.format(locale, "%.2f", meters / 1000.0))
            val kcal = done.sumOf { it.caloriesKcal ?: 0.0 }
            if (kcal > 0) parts += stringResource(R.string.summary_metric_calories, formatSetWeight(kcal, locale))
            parts.joinToString(" · ")
        }
    }
}
