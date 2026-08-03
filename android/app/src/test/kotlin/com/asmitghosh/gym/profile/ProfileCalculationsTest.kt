package com.asmitghosh.gym.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileCalculationsTest {
    @Test
    fun `bmi calculates from metric height and weight`() {
        assertEquals(22.9, calculateBmi(70.0, 175.0)!!, 0.1)
    }

    @Test
    fun `body fat estimate requires required circumference inputs`() {
        assertNull(calculateBodyFatPercent("Male", 175.0, 82.0, null, null))
        assertNull(calculateBodyFatPercent("Female", 165.0, 75.0, 32.0, null))
    }

    @Test
    fun `body fat estimate returns plausible value when measurements are complete`() {
        val male = calculateBodyFatPercent("Male", 175.0, 82.0, 38.0, null)
        val female = calculateBodyFatPercent("Female", 165.0, 75.0, 32.0, 95.0)

        assertEquals(8.2, male!!, 0.1)
        assertEquals(4.5, female!!, 0.1)
    }
}
