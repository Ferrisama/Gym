package com.asmitghosh.gym.parselog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultRowMapperTest {

    @Test
    fun `maps workout details and uncertain confidence`() {
        val rows = ParseResult.Workout(
            sets = listOf(
                ParsedSet("Bench press", 70.0, 8, 8.5, Confidence.CONFIDENT),
                ParsedSet("Machine press", null, null, null, Confidence.UNCERTAIN),
            ),
            notes = null,
        ).toResultRows()

        assertEquals("70 kg | 8 reps | RPE 8.5", rows[0].secondaryText)
        assertFalse(rows[0].isUncertain)
        assertEquals("No details", rows[1].secondaryText)
        assertTrue(rows[1].isUncertain)
    }

    @Test
    fun `maps meal quantity and all available macros`() {
        val rows = ParseResult.Meal(
            mealType = "lunch",
            items = listOf(
                ParsedMealItem("Dal", "one bowl", 220.0, 12.0, 34.0, 4.0, Confidence.UNCERTAIN),
            ),
        ).toResultRows()

        assertEquals("one bowl | 220 kcal | P 12 g | C 34 g | F 4 g", rows.single().secondaryText)
        assertTrue(rows.single().isUncertain)
    }
}
