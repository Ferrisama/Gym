package com.asmitghosh.gym.profile

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class ProfileCatalog(
    val ethnicities: List<String>,
    val phenotypes: List<String>,
    val dietaryPatterns: List<String>,
    val bodyFatEquations: List<String>,
    val fieldInfo: Map<String, String>,
    val familyHistoryBase: List<String>,
    val familyHistoryByEthnicity: Map<String, List<String>>,
) {
    fun familyHistoryOptions(ethnicity: String): List<String> {
        return ((familyHistoryByEthnicity[ethnicity] ?: emptyList()) + familyHistoryBase).distinct()
    }

    fun info(key: String): String = fieldInfo[key].orEmpty()
}

interface ProfileCatalogProvider {
    fun load(): ProfileCatalog
}

class AssetProfileCatalogProvider(private val context: Context) : ProfileCatalogProvider {
    override fun load(): ProfileCatalog {
        val json = context.assets.open("profile_catalog.json").bufferedReader().use { it.readText() }
        return profileCatalogJson.decodeFromString(json)
    }
}

private val profileCatalogJson = Json { ignoreUnknownKeys = true }

val fallbackProfileCatalog = ProfileCatalog(
    ethnicities = listOf("South Asian", "East Asian", "Black / African ancestry", "White / European ancestry", "Prefer not to say"),
    phenotypes = listOf("Lean", "Athletic", "Average", "Higher body fat", "Muscular", "Prefer not to say"),
    dietaryPatterns = listOf("Omnivore", "Vegetarian", "Vegan", "High-protein", "No fixed pattern"),
    bodyFatEquations = listOf("Male", "Female"),
    fieldInfo = mapOf(
        "ethnicity" to "Used only as personal context and to surface common family-history checklist items.",
        "phenotype" to "A broad self-description of body type or training context.",
        "dietaryPattern" to "Used for nutrition context and future food suggestions.",
        "bodyFatEquation" to "Used for the circumference-based body-fat estimate.",
        "weightKg" to "Used for BMI and body-composition tracking.",
        "heightCm" to "Used for BMI and circumference-based body-fat estimate.",
        "waistCm" to "Required for body-fat estimate.",
        "neckCm" to "Required for body-fat estimate.",
        "hipCm" to "Required for the female body-fat equation.",
        "bmi" to "BMI is a rough population metric and can be misleading for muscular people.",
        "bodyFatPercent" to "Treat this as a trend estimate, not a clinical measurement.",
        "familyHistory" to "Common screening prompts, not a prediction.",
        "activeGoal" to "Short description of the goal this app should optimize around.",
    ),
    familyHistoryBase = listOf("Type 2 diabetes", "High blood pressure", "Heart disease", "High cholesterol"),
    familyHistoryByEthnicity = emptyMap(),
)
