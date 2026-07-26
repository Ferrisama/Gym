package com.asmitghosh.gym.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogTest {
    @Test
    fun `configured equipment filters machine exercises but retains bodyweight options`() {
        val available = ExerciseCatalog.availableExercises(setOf("dumbbells"))

        assertTrue(available.any { it.key == "push_up" })
        assertTrue(available.any { it.key == "dumbbell_row" })
        assertFalse(available.any { it.key == "leg_press" })
    }

    @Test
    fun `empty equipment setup leaves full catalogue available`() {
        assertEqualsCatalog(ExerciseCatalog.exercises, ExerciseCatalog.availableExercises(emptySet()))
    }

    private fun assertEqualsCatalog(expected: List<ExerciseOption>, actual: List<ExerciseOption>) {
        assertTrue(expected.map { it.key } == actual.map { it.key })
    }
}
