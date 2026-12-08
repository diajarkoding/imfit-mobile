package com.diajarkoding.imfit.data.repository

import com.diajarkoding.imfit.domain.model.Exercise
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExerciseCatalogMemoryCache @Inject constructor() {
    private data class Entry(val exercises: List<Exercise>, val loadedAtMs: Long)

    private val entries = ConcurrentHashMap<Int, Entry>()

    fun get(categoryId: Int?): List<Exercise>? = entries[key(categoryId)]?.exercises

    fun isFresh(categoryId: Int?, nowMs: Long = System.currentTimeMillis()): Boolean =
        entries[key(categoryId)]?.let { nowMs - it.loadedAtMs < FRESH_MS } == true

    fun put(categoryId: Int?, exercises: List<Exercise>, nowMs: Long = System.currentTimeMillis()) {
        entries[key(categoryId)] = Entry(exercises, nowMs)
    }

    fun clear() = entries.clear()

    private fun key(categoryId: Int?) = categoryId ?: ALL_KEY

    private companion object {
        const val ALL_KEY = -1
        const val FRESH_MS = 60_000L
    }
}
