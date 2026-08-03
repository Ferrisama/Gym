package com.asmitghosh.gym.coach

import kotlinx.serialization.Serializable

@Serializable
data class CoachRequest(
    val generatedOn: String,
    val activeGoal: String? = null,
    val week: CoachPeriodStats,
    val month: CoachPeriodStats,
    val recentProgress: List<CoachExerciseProgress>,
)

@Serializable
data class CoachPeriodStats(
    val days: Int,
    val caloriesConsumedKcal: Double,
    val caloriesBurnedKcal: Double,
    val proteinG: Double,
    val trainingMinutes: Int,
    val workoutCount: Int,
)

@Serializable
data class CoachExerciseProgress(
    val exerciseName: String,
    val latestWeightKg: Double? = null,
    val previousWeightKg: Double? = null,
)

@Serializable
data class CoachSummary(
    val weeklySummary: String,
    val monthlySummary: String,
    val readiness: String,
    val suggestions: List<String>,
    val cautions: List<String> = emptyList(),
)

fun interface CoachService {
    suspend fun summarize(request: CoachRequest): CoachSummary
}
