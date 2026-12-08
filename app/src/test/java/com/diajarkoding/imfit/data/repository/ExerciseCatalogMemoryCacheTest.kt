package com.diajarkoding.imfit.data.repository

import com.diajarkoding.imfit.domain.model.Exercise
import com.diajarkoding.imfit.domain.model.MuscleCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogMemoryCacheTest {
    private val bench = Exercise("bench", "Bench Press", MuscleCategory.CHEST, "")

    @Test fun missingCategoryHasNoDataAndIsNotFresh() {
        val cache = ExerciseCatalogMemoryCache()
        assertNull(cache.get(1))
        assertFalse(cache.isFresh(1, nowMs = 0))
    }

    @Test fun storedCategoryIsServedAndFreshOnlyWithinTheWindow() {
        val cache = ExerciseCatalogMemoryCache()
        cache.put(1, listOf(bench), nowMs = 1_000)
        assertEquals(listOf(bench), cache.get(1))
        assertTrue(cache.isFresh(1, nowMs = 60_999))
        assertFalse(cache.isFresh(1, nowMs = 61_000))
    }

    @Test fun allCategoriesKeyIsSeparateFromNumericCategories() {
        val cache = ExerciseCatalogMemoryCache()
        cache.put(null, listOf(bench), nowMs = 0)
        assertNull(cache.get(1))
        assertEquals(listOf(bench), cache.get(null))
        cache.clear()
        assertNull(cache.get(null))
    }
}
