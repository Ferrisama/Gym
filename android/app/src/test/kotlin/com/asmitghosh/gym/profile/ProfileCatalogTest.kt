package com.asmitghosh.gym.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileCatalogTest {
    @Test
    fun `family history merges ethnicity specific prompts before base prompts`() {
        val catalog = ProfileCatalog(
            ethnicities = listOf("South Asian"),
            phenotypes = emptyList(),
            dietaryPatterns = emptyList(),
            bodyFatEquations = emptyList(),
            fieldInfo = mapOf("bmi" to "BMI info"),
            familyHistoryBase = listOf("Type 2 diabetes", "Heart disease"),
            familyHistoryByEthnicity = mapOf("South Asian" to listOf("Coronary artery disease", "Heart disease")),
        )

        assertEquals(
            listOf("Coronary artery disease", "Heart disease", "Type 2 diabetes"),
            catalog.familyHistoryOptions("South Asian"),
        )
        assertEquals("BMI info", catalog.info("bmi"))
    }

    @Test
    fun `fallback catalog has required profile data`() {
        assertTrue(fallbackProfileCatalog.ethnicities.isNotEmpty())
        assertTrue(fallbackProfileCatalog.fieldInfo.containsKey("familyHistory"))
    }
}
