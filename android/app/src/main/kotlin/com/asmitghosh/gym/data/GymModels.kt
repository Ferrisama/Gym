package com.asmitghosh.gym.data

import com.asmitghosh.gym.parselog.Confidence
import com.asmitghosh.gym.parselog.LogType
import com.asmitghosh.gym.parselog.ParseResult
import com.asmitghosh.gym.parselog.ParsedMealItem
import com.asmitghosh.gym.parselog.ParsedSet
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class GymSnapshot(
    val profile: UserProfile? = null,
    val programs: List<WorkoutProgram> = emptyList(),
    val routines: List<WorkoutRoutine> = emptyList(),
    val biomarkers: List<BiomarkerRecord> = emptyList(),
    val workouts: List<SavedWorkout> = emptyList(),
    val meals: List<SavedMeal> = emptyList(),
    val activitySessions: List<SavedActivitySession> = emptyList(),
    val gymEquipment: List<String> = emptyList(),
) {
    fun timeline(): List<TimelineEntry> {
        val activitiesByWorkout = activitySessions.mapNotNull { activity ->
            activity.linkedWorkoutId?.let { it to activity }
        }.toMap()
        return (
            workouts.map { TimelineEntry.Workout(it, activitiesByWorkout[it.id]) } +
                meals.map(TimelineEntry::Meal) +
                activitySessions.filter { it.linkedWorkoutId == null }.map(TimelineEntry::HealthActivity)
            )
            .sortedWith(compareByDescending<TimelineEntry> { it.date }.thenByDescending { it.createdAt })
    }
}

@Serializable
data class UserProfile(
    val ethnicity: String? = null,
    val dietaryPattern: String? = null,
    val bodyCompositionBaseline: JsonObject? = null,
    val familyHealthHistory: String? = null,
    val activeGoal: String? = null,
)

@Serializable
data class WorkoutProgram(
    val id: String,
    val name: String,
    val description: String,
    val startsOn: String,
    val endsOn: String? = null,
    val isActive: Boolean,
)

@Serializable
data class WorkoutRoutine(
    val id: String,
    val programId: String? = null,
    val name: String,
    val notes: String? = null,
    val isActive: Boolean,
    val createdAt: String,
    val exercises: List<RoutineExercise>,
)

@Serializable
data class RoutineExercise(
    val id: String,
    val exerciseKey: String? = null,
    val exerciseName: String,
    val notes: String? = null,
    val setTargets: List<RoutineSetTarget>,
)

@Serializable
data class RoutineSetTarget(
    val id: String,
    val setType: String = "working",
    val targetWeightKg: Double? = null,
    val repsMin: Int? = null,
    val repsMax: Int? = null,
    val rpe: Double? = null,
    val restSeconds: Int? = null,
)

@Serializable
data class BiomarkerRecord(
    val id: String,
    val recordedOn: String,
    val markers: JsonObject,
    val notes: String? = null,
)

@Serializable
data class SavedSet(
    val exerciseName: String,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val rpe: Double? = null,
    val confidence: Confidence,
    val exerciseKey: String? = null,
) {
    fun toParsed() = ParsedSet(exerciseName, weightKg, reps, rpe, confidence)
}

@Serializable
data class SavedWorkout(
    val id: String,
    val performedOn: String,
    val rawText: String? = null,
    val notes: String? = null,
    val createdAt: String,
    val sets: List<SavedSet>,
    val startedAt: String? = null,
    val endedAt: String? = null,
    val activitySessionId: String? = null,
    val routineTemplateId: String? = null,
) {
    fun toParseResult() = ParseResult.Workout(sets.map(SavedSet::toParsed), notes)
}

@Serializable
data class SavedMealItem(
    val foodName: String,
    val quantityDescription: String,
    val caloriesKcal: Double? = null,
    val proteinG: Double? = null,
    val carbsG: Double? = null,
    val fatG: Double? = null,
    val confidence: Confidence,
) {
    fun toParsed() = ParsedMealItem(
        foodName, quantityDescription, caloriesKcal, proteinG, carbsG, fatG, confidence,
    )
}

@Serializable
data class SavedMeal(
    val id: String,
    val eatenOn: String,
    val mealType: String,
    val rawText: String? = null,
    val createdAt: String,
    val items: List<SavedMealItem>,
) {
    fun toParseResult() = ParseResult.Meal(mealType, items.map(SavedMealItem::toParsed))
}

@Serializable
data class SavedHealthActivity(
    val id: String,
    val sourceRecordId: String,
    val recordType: String,
    val activityType: String,
    val startedAt: String,
    val endedAt: String? = null,
    val value: JsonObject = JsonObject(emptyMap()),
    val dataOrigin: String? = null,
    val sourceDevice: String? = null,
    val lastModifiedAt: String? = null,
    val createdAt: String,
) {
    fun detail(): String {
        val details = buildList {
            value["durationMinutes"]?.jsonPrimitive?.doubleOrNull?.let {
                add("${it.toInt()} min")
            }
            value["distanceKm"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }?.let {
                add(String.format(Locale.US, "%.1f km", it))
            }
            value["totalCaloriesKcal"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }?.let {
                add("${it.toInt()} kcal")
            }
            value["averageHeartRateBpm"]?.jsonPrimitive?.doubleOrNull?.takeIf { it > 0.0 }?.let {
                add("${it.toInt()} bpm avg")
            }
        }
        return details.ifEmpty { listOf("Health Connect session") }.joinToString(" | ")
    }
}

@Serializable
data class SavedActivitySession(
    val id: String,
    val reconciliationKey: String,
    val activityType: String,
    val category: String,
    val startedAt: String,
    val endedAt: String,
    val durationMinutes: Int,
    val caloriesKcal: Double? = null,
    val distanceKm: Double? = null,
    val averageHeartRateBpm: Int? = null,
    val maximumHeartRateBpm: Int? = null,
    val primarySource: String? = null,
    val sourcePackages: List<String> = emptyList(),
    val sourceKind: String,
    val linkedWorkoutId: String? = null,
    val createdAt: String,
) {
    fun detail(): String = buildList {
        if (durationMinutes > 0) add("$durationMinutes min")
        distanceKm?.takeIf { it > 0.0 }?.let { add(String.format(Locale.US, "%.1f km", it)) }
        caloriesKcal?.takeIf { it > 0.0 }?.let { add("${it.toInt()} kcal") }
        averageHeartRateBpm?.takeIf { it > 0 }?.let { add("$it bpm avg") }
    }.ifEmpty { listOf("Recorded activity") }.joinToString(" | ")
}

sealed interface TimelineEntry {
    val id: String
    val date: String
    val createdAt: String
    val logType: LogType?
    val rawText: String
    val parseResult: ParseResult?
    val title: String
    val detail: String

    data class Workout(
        val value: SavedWorkout,
        val activity: SavedActivitySession? = null,
    ) : TimelineEntry {
        override val id = value.id
        override val date = value.performedOn
        override val createdAt = value.startedAt ?: value.createdAt
        override val logType = LogType.WORKOUT
        override val rawText = value.rawText.orEmpty()
        override val parseResult = value.toParseResult()
        override val title = parseResult.sets.firstOrNull()?.exerciseName ?: "Workout"
        override val detail = buildList {
            add("${parseResult.sets.size} sets")
            activity?.let { add(it.detail()) }
        }.joinToString(" | ")
    }

    data class Meal(val value: SavedMeal) : TimelineEntry {
        override val id = value.id
        override val date = value.eatenOn
        override val createdAt = value.createdAt
        override val logType = LogType.MEAL
        override val rawText = value.rawText.orEmpty()
        override val parseResult = value.toParseResult()
        override val title = parseResult.mealType?.replaceFirstChar(Char::uppercase) ?: "Meal"
        override val detail = "${parseResult.items.size} foods | " +
            "${parseResult.items.sumOf { it.caloriesKcal ?: 0.0 }.toInt()} kcal"
    }

    data class HealthActivity(val value: SavedActivitySession) : TimelineEntry {
        override val id = value.id
        override val date = Instant.parse(value.startedAt)
            .atZone(ZoneId.systemDefault()).toLocalDate().toString()
        override val createdAt = value.startedAt
        override val logType: LogType? = null
        override val rawText = ""
        override val parseResult: ParseResult? = null
        override val title = value.activityType
        override val detail = value.detail()
    }
}

data class DashboardSummary(
    val date: String,
    val caloriesKcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val activityCaloriesKcal: Double,
    val trainingMinutes: Int,
    val weekCaloriesKcal: Double,
    val weekProteinG: Double,
    val weekActivityCaloriesKcal: Double,
    val weekTrainingMinutes: Int,
    val weekWorkoutCount: Int,
    val recentProgress: List<ExerciseProgress>,
)

data class ExerciseProgress(
    val exerciseName: String,
    val latestWeightKg: Double?,
    val previousWeightKg: Double?,
)
