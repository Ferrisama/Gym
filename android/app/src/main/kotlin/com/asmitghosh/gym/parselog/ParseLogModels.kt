package com.asmitghosh.gym.parselog

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class LogType(val wireValue: String) {
    WORKOUT("workout"),
    MEAL("meal"),
}

@Serializable
enum class Confidence {
    @SerialName("confident")
    CONFIDENT,

    @SerialName("uncertain")
    UNCERTAIN,
}

data class ParseLogRequest(
    val logType: LogType,
    val rawText: String,
    val date: String,
)

data class ParsedSet(
    val exerciseName: String,
    val weightKg: Double?,
    val reps: Int?,
    val rpe: Double?,
    val confidence: Confidence,
)

data class ParsedMealItem(
    val foodName: String,
    val quantityDescription: String,
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbsG: Double?,
    val fatG: Double?,
    val confidence: Confidence,
)

sealed interface ParseResult {
    data class Workout(
        val sets: List<ParsedSet>,
        val notes: String?,
    ) : ParseResult

    data class Meal(
        val mealType: String?,
        val items: List<ParsedMealItem>,
    ) : ParseResult
}

sealed interface ParseLogResult {
    data class Success(val result: ParseResult) : ParseLogResult
    data class Failure(val message: String) : ParseLogResult
}

class ParseLogHttpException(
    val statusCode: Int,
    message: String,
) : Exception(message)

@Serializable
internal data class ParsedSetDto(
    val exerciseName: String,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val rpe: Double? = null,
    val confidence: Confidence,
)

@Serializable
internal data class ParsedMealItemDto(
    val foodName: String,
    val quantityDescription: String,
    val caloriesKcal: Double? = null,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    val confidence: Confidence,
)

@Serializable
internal data class WorkoutResultDto(
    val sets: List<ParsedSetDto>,
    val notes: String? = null,
)

@Serializable
internal data class MealResultDto(
    val mealType: String? = null,
    val items: List<ParsedMealItemDto>,
)
