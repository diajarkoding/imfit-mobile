package com.diajarkoding.imfit.core.utils

import com.diajarkoding.imfit.R
import com.diajarkoding.imfit.domain.model.MAX_REST_SECONDS
import com.diajarkoding.imfit.domain.model.TrackingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorTest {

    @Test
    fun `validateEmail handles blank invalid and valid inputs`() {
        assertEquals(ValidationResult.Invalid(R.string.error_email_required), Validator.validateEmail(""))
        assertEquals(ValidationResult.Invalid(R.string.error_email_required), Validator.validateEmail("   "))
        assertEquals(ValidationResult.Invalid(R.string.error_email_invalid), Validator.validateEmail("not-an-email"))
        assertEquals(ValidationResult.Valid, Validator.validateEmail("demo@imfit.com"))
    }

    @Test
    fun `validatePassword enforces unified 8-char upper lower digit policy`() {
        assertEquals(ValidationResult.Invalid(R.string.error_password_required), Validator.validatePassword(""))
        assertEquals(ValidationResult.Invalid(R.string.auth_password_strength), Validator.validatePassword("Pass12"))
        assertEquals(ValidationResult.Invalid(R.string.auth_password_strength), Validator.validatePassword("password123"))
        assertEquals(ValidationResult.Invalid(R.string.auth_password_strength), Validator.validatePassword("PASSWORD123"))
        assertEquals(ValidationResult.Invalid(R.string.auth_password_strength), Validator.validatePassword("PasswordOnly"))
        assertEquals(ValidationResult.Valid, Validator.validatePassword("Password123"))
    }

    @Test
    fun `validateConfirmPassword verifies required and matching value`() {
        assertEquals(
            ValidationResult.Invalid(R.string.error_confirm_password_required),
            Validator.validateConfirmPassword("Password123", "")
        )
        assertEquals(
            ValidationResult.Invalid(R.string.error_password_mismatch),
            Validator.validateConfirmPassword("Password123", "Password124")
        )
        assertEquals(ValidationResult.Valid, Validator.validateConfirmPassword("Password123", "Password123"))
    }

    @Test
    fun `validateRestTimerDuration rejects zero and out of range`() {
        assertEquals(
            ValidationResult.Invalid(R.string.rest_timer_invalid_duration),
            Validator.validateRestTimerDuration(0)
        )
        assertEquals(
            ValidationResult.Invalid(R.string.rest_timer_invalid_duration),
            Validator.validateRestTimerDuration(MAX_REST_SECONDS + 1)
        )
        assertEquals(ValidationResult.Valid, Validator.validateRestTimerDuration(1))
        assertEquals(ValidationResult.Valid, Validator.validateRestTimerDuration(MAX_REST_SECONDS))
    }

    @Test
    fun `validateRoutineSetInputs flags exact invalid fields for weight reps and duration`() {
        val validWeightReps = Validator.validateRoutineSetInputs(
            weight = "60",
            reps = "10",
            duration = "",
            rest = "90",
            trackingType = TrackingType.WEIGHT_REPS
        )
        assertTrue(validWeightReps.isValid)
        assertNull(validWeightReps.messageRes)

        val badWeight = Validator.validateRoutineSetInputs(
            weight = "1200",
            reps = "10",
            duration = "",
            rest = "90",
            trackingType = TrackingType.WEIGHT_REPS
        )
        assertFalse(badWeight.isValid)
        assertTrue(badWeight.weightInvalid)
        assertFalse(badWeight.repsInvalid)
        assertEquals(R.string.routine_set_error_weight, badWeight.messageRes)

        val badReps = Validator.validateRoutineSetInputs(
            weight = "20",
            reps = "0",
            duration = "",
            rest = "90",
            trackingType = TrackingType.WEIGHT_REPS
        )
        assertFalse(badReps.isValid)
        assertTrue(badReps.repsInvalid)
        assertEquals(R.string.routine_set_error_reps, badReps.messageRes)

        val badDuration = Validator.validateRoutineSetInputs(
            weight = "",
            reps = "",
            duration = "00:00:00",
            rest = "60",
            trackingType = TrackingType.DURATION
        )
        assertFalse(badDuration.isValid)
        assertTrue(badDuration.durationInvalid)
        assertEquals(R.string.routine_set_error_duration, badDuration.messageRes)

        val badRest = Validator.validateRoutineSetInputs(
            weight = "",
            reps = "",
            duration = "00:05:00",
            rest = "900",
            trackingType = TrackingType.DURATION
        )
        assertFalse(badRest.isValid)
        assertTrue(badRest.restInvalid)
        assertEquals(R.string.routine_set_error_rest, badRest.messageRes)
    }
}
