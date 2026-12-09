package com.diajarkoding.imfit.core.utils

import android.util.Patterns
import androidx.annotation.StringRes
import com.diajarkoding.imfit.R
import com.diajarkoding.imfit.domain.model.MAX_REST_SECONDS
import com.diajarkoding.imfit.domain.model.TrackingType
import com.diajarkoding.imfit.domain.model.isTwoDecimalIn
import com.diajarkoding.imfit.presentation.ui.workout.parseRoutineDurationSeconds

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(@StringRes val messageRes: Int) : ValidationResult

    val errorOrNull: Int?
        get() = (this as? Invalid)?.messageRes
}

data class SetRowValidationResult(
    val weightInvalid: Boolean = false,
    val repsInvalid: Boolean = false,
    val durationInvalid: Boolean = false,
    val restInvalid: Boolean = false,
    @StringRes val messageRes: Int? = null
) {
    val isValid: Boolean
        get() = !weightInvalid && !repsInvalid && !durationInvalid && !restInvalid
}

object Validator {

    private val EMAIL_REGEX =
        "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$".toRegex()

    fun isNotEmpty(text: String): Boolean = text.isNotBlank()

    fun isUsernameValid(email: String): Boolean = isEmailValid(email)

    fun isEmailValid(email: String): Boolean {
        if (email.isBlank()) return false
        val platformMatcher = runCatching { Patterns.EMAIL_ADDRESS?.matcher(email) }.getOrNull()
        return platformMatcher?.matches() ?: EMAIL_REGEX.matches(email.trim())
    }

    fun isPasswordValid(password: String): Boolean =
        password.length >= 8 &&
            password.any(Char::isUpperCase) &&
            password.any(Char::isLowerCase) &&
            password.any(Char::isDigit)

    fun validateRequiredText(
        text: String,
        @StringRes requiredErrorRes: Int
    ): ValidationResult =
        if (isNotEmpty(text)) ValidationResult.Valid else ValidationResult.Invalid(requiredErrorRes)

    fun validateEmail(email: String): ValidationResult = when {
        email.isBlank() -> ValidationResult.Invalid(R.string.error_email_required)
        !isEmailValid(email) -> ValidationResult.Invalid(R.string.error_email_invalid)
        else -> ValidationResult.Valid
    }

    fun validatePassword(password: String): ValidationResult = when {
        password.isBlank() -> ValidationResult.Invalid(R.string.error_password_required)
        !isPasswordValid(password) -> ValidationResult.Invalid(R.string.auth_password_strength)
        else -> ValidationResult.Valid
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): ValidationResult = when {
        confirmPassword.isBlank() -> ValidationResult.Invalid(R.string.error_confirm_password_required)
        password != confirmPassword -> ValidationResult.Invalid(R.string.error_password_mismatch)
        else -> ValidationResult.Valid
    }

    fun validateRestTimerDuration(seconds: Int): ValidationResult =
        if (seconds in 1..MAX_REST_SECONDS) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(R.string.rest_timer_invalid_duration)
        }

    fun validateRoutineSetInputs(
        weight: String,
        reps: String,
        duration: String,
        rest: String,
        trackingType: TrackingType
    ): SetRowValidationResult {
        val durationBased =
            trackingType == TrackingType.DURATION || trackingType == TrackingType.DISTANCE_DURATION

        val weightInvalid = if (durationBased) {
            false
        } else {
            val parsed = weight.trim().replace(',', '.').toDoubleOrNull()
            parsed == null || !parsed.isTwoDecimalIn(0.0, 1000.0)
        }

        val repsInvalid = if (durationBased) {
            false
        } else {
            val parsed = reps.trim().toIntOrNull()
            parsed == null || parsed !in 1..100
        }

        val durationInvalid = if (durationBased) {
            parseRoutineDurationSeconds(duration.trim()) == null
        } else {
            false
        }

        val parsedRest = rest.trim().toIntOrNull()
        val restInvalid = parsedRest == null || parsedRest !in 0..600

        val messageRes = when {
            weightInvalid -> R.string.routine_set_error_weight
            repsInvalid -> R.string.routine_set_error_reps
            durationInvalid -> R.string.routine_set_error_duration
            restInvalid -> R.string.routine_set_error_rest
            else -> null
        }

        return SetRowValidationResult(
            weightInvalid = weightInvalid,
            repsInvalid = repsInvalid,
            durationInvalid = durationInvalid,
            restInvalid = restInvalid,
            messageRes = messageRes
        )
    }
}
