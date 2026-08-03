package com.asmitghosh.gym.data

import com.asmitghosh.gym.parselog.LogType
import com.asmitghosh.gym.parselog.ParseResult
import com.asmitghosh.gym.parselog.toJsonObject
import com.asmitghosh.gym.health.HealthSessionImport
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val gymJson = Json { ignoreUnknownKeys = true }

sealed interface GymResult<out T> {
    data class Success<T>(val value: T) : GymResult<T>
    data class Failure(val message: String) : GymResult<Nothing>
}

data class ProfileInput(
    val ethnicity: String,
    val dietaryPattern: String,
    val bodyCompositionBaseline: JsonObject,
    val familyHealthHistory: String,
    val activeGoal: String,
)

data class ProgramInput(
    val name: String,
    val description: String,
    val startsOn: String,
    val endsOn: String?,
    val isActive: Boolean,
)

data class WorkoutRoutineInput(
    val name: String,
    val notes: String,
    val programId: String?,
    val exercises: List<RoutineExerciseInput>,
)

data class RoutineExerciseInput(
    val exerciseKey: String?,
    val exerciseName: String,
    val notes: String,
    val setTargets: List<RoutineSetTargetInput>,
)

data class RoutineSetTargetInput(
    val setType: String = "working",
    val targetWeightKg: Double?,
    val repsMin: Int?,
    val repsMax: Int?,
    val rpe: Double?,
    val restSeconds: Int?,
)

data class BiomarkerInput(
    val recordedOn: String,
    val markers: JsonObject,
    val notes: String,
)

data class UpdateLogInput(
    val id: String,
    val logType: LogType,
    val date: String,
    val rawText: String,
    val result: ParseResult,
)

data class EnrichedWorkoutInput(
    val date: String,
    val rawText: String,
    val result: ParseResult.Workout,
    val startedAt: String,
    val endedAt: String,
    val activitySessionId: String?,
    val routineTemplateId: String? = null,
)

interface GymRepository {
    suspend fun loadSnapshot(): GymResult<GymSnapshot>
    suspend fun deleteLog(id: String, logType: LogType): GymResult<Unit>
    suspend fun updateLog(input: UpdateLogInput): GymResult<Unit>
    suspend fun saveProfile(input: ProfileInput): GymResult<Unit>
    suspend fun saveProgram(input: ProgramInput): GymResult<Unit>
    suspend fun saveRoutine(input: WorkoutRoutineInput): GymResult<String>
    suspend fun saveBiomarker(input: BiomarkerInput): GymResult<Unit>
    suspend fun setActiveProgram(id: String): GymResult<Unit>
    suspend fun importHealthActivities(activities: List<HealthSessionImport>): GymResult<Int>
    suspend fun saveGymEquipment(equipmentKeys: Set<String>): GymResult<Unit>
    suspend fun saveEnrichedWorkout(input: EnrichedWorkoutInput): GymResult<String>
    suspend fun unlinkWorkoutActivity(workoutId: String): GymResult<Unit>
}

class RpcGymRepository(
    private val invokeRpc: suspend (String, JsonObject) -> String,
) : GymRepository {
    override suspend fun loadSnapshot(): GymResult<GymSnapshot> = call {
        val snapshot: GymSnapshot = gymJson.decodeFromString(
            invokeRpc("get_gym_snapshot", buildJsonObject { }),
        )
        val workouts: List<SavedWorkout> = gymJson.decodeFromString(
            invokeRpc("get_workouts_v2", buildJsonObject { }),
        )
        val routines: List<WorkoutRoutine> = gymJson.decodeFromString(
            invokeRpc("get_workout_routines", buildJsonObject { }),
        )
        val sessions: List<SavedActivitySession> = gymJson.decodeFromString(
            invokeRpc("get_activity_sessions", buildJsonObject {
                put("p_since", LocalDate.now().minusDays(90).toString())
            }),
        )
        val equipment: List<String> = gymJson.decodeFromString(
            invokeRpc("get_gym_equipment", buildJsonObject { }),
        )
        snapshot.copy(
            workouts = workouts,
            routines = routines,
            activitySessions = sessions,
            gymEquipment = equipment,
        )
    }

    override suspend fun deleteLog(id: String, logType: LogType): GymResult<Unit> = call {
        invokeRpc("delete_log", buildJsonObject {
            put("p_id", id)
            put("p_log_type", logType.wireValue)
        })
        Unit
    }

    override suspend fun updateLog(input: UpdateLogInput): GymResult<Unit> = call {
        invokeRpc("update_parsed_log", buildJsonObject {
            put("p_id", input.id)
            put("p_log_type", input.logType.wireValue)
            put("p_date", input.date)
            put("p_raw_text", input.rawText)
            put("p_result", input.result.toJsonObject())
        })
        Unit
    }

    override suspend fun saveProfile(input: ProfileInput): GymResult<Unit> = call {
        invokeRpc("save_profile", buildJsonObject {
            put("p_ethnicity", input.ethnicity)
            put("p_dietary_pattern", input.dietaryPattern)
            put("p_body_composition_baseline", input.bodyCompositionBaseline)
            put("p_family_health_history", input.familyHealthHistory)
            put("p_active_goal", input.activeGoal)
        })
        Unit
    }

    override suspend fun saveProgram(input: ProgramInput): GymResult<Unit> = call {
        invokeRpc("save_program", buildJsonObject {
            put("p_name", input.name)
            put("p_description", input.description)
            put("p_starts_on", input.startsOn)
            put("p_ends_on", input.endsOn?.let(::JsonPrimitive) ?: JsonNull)
            put("p_is_active", input.isActive)
        })
        Unit
    }

    override suspend fun saveRoutine(input: WorkoutRoutineInput): GymResult<String> = call {
        gymJson.decodeFromString(
            invokeRpc("save_workout_routine", buildJsonObject {
                put("p_name", input.name)
                put("p_notes", input.notes)
                put("p_program_id", input.programId?.let(::JsonPrimitive) ?: JsonNull)
                put("p_exercises", input.exercises.toRoutineJsonArray())
            }),
        )
    }

    override suspend fun saveBiomarker(input: BiomarkerInput): GymResult<Unit> = call {
        invokeRpc("save_biomarker", buildJsonObject {
            put("p_recorded_on", input.recordedOn)
            put("p_markers", input.markers)
            put("p_notes", input.notes)
        })
        Unit
    }

    override suspend fun setActiveProgram(id: String): GymResult<Unit> = call {
        invokeRpc("set_active_program", buildJsonObject { put("p_id", id) })
        Unit
    }

    override suspend fun importHealthActivities(
        activities: List<HealthSessionImport>,
    ): GymResult<Int> = call {
        val since = LocalDate.now().minusDays(30).toString()
        val payload = JsonArray(activities.map { activity ->
            buildJsonObject {
                put("sourceRecordId", activity.sourceRecordId)
                put("recordType", "exercise_session")
                put("activityType", activity.activityType)
                put("startedAt", activity.startedAt)
                put("endedAt", activity.endedAt)
                put("dataOrigin", activity.dataOrigin)
                activity.sourceDevice?.let { put("sourceDevice", it) }
                put("lastModifiedAt", activity.lastModifiedAt)
                put("value", buildJsonObject {
                    put("durationMinutes", activity.durationMinutes)
                    activity.distanceKm?.let { put("distanceKm", it) }
                    activity.totalCaloriesKcal?.let { put("totalCaloriesKcal", it) }
                    activity.averageHeartRateBpm?.let { put("averageHeartRateBpm", it) }
                    activity.maximumHeartRateBpm?.let { put("maximumHeartRateBpm", it) }
                    activity.averageSpeedKph?.let { put("averageSpeedKph", it) }
                })
            }
        })
        invokeRpc("import_health_connect_activities", buildJsonObject {
            put("p_activities", payload)
        })

        val rawActivities: List<SavedHealthActivity> = gymJson.decodeFromString(
            invokeRpc("get_health_activities", buildJsonObject { put("p_since", since) }),
        )
        val reconciled = HealthActivityReconciler.reconcile(rawActivities)
        invokeRpc("save_reconciled_activity_sessions", buildJsonObject {
            put("p_since", since)
            put("p_sessions", reconciled.toJsonArray())
        })
        reconciled.size
    }

    override suspend fun saveGymEquipment(equipmentKeys: Set<String>): GymResult<Unit> = call {
        invokeRpc("save_gym_equipment", buildJsonObject {
            put("p_equipment_keys", JsonArray(equipmentKeys.sorted().map(::JsonPrimitive)))
        })
        Unit
    }

    override suspend fun saveEnrichedWorkout(input: EnrichedWorkoutInput): GymResult<String> = call {
        gymJson.decodeFromString(
            invokeRpc("save_enriched_workout", buildJsonObject {
                put("p_date", input.date)
                put("p_raw_text", input.rawText)
                put("p_result", input.result.toJsonObject())
                put("p_started_at", input.startedAt)
                put("p_ended_at", input.endedAt)
                put(
                    "p_activity_session_id",
                    input.activitySessionId?.let(::JsonPrimitive) ?: JsonNull,
                )
                put(
                    "p_routine_template_id",
                    input.routineTemplateId?.let(::JsonPrimitive) ?: JsonNull,
                )
            }),
        )
    }

    override suspend fun unlinkWorkoutActivity(workoutId: String): GymResult<Unit> = call {
        invokeRpc("unlink_workout_activity", buildJsonObject { put("p_workout_id", workoutId) })
        Unit
    }

    private suspend fun <T> call(block: suspend () -> T): GymResult<T> {
        return try {
            GymResult.Success(block())
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: SerializationException) {
            GymResult.Failure("Invalid response from database")
        } catch (exception: IOException) {
            GymResult.Failure("Network error: ${exception.message ?: "unknown"}")
        } catch (exception: Exception) {
            GymResult.Failure("Request failed: ${exception.message ?: "unknown"}")
        }
    }
}

private fun List<RoutineExerciseInput>.toRoutineJsonArray(): JsonArray = JsonArray(map { exercise ->
    buildJsonObject {
        exercise.exerciseKey?.let { put("exerciseKey", it) }
        put("exerciseName", exercise.exerciseName)
        put("notes", exercise.notes)
        put("setTargets", JsonArray(exercise.setTargets.map { target ->
            buildJsonObject {
                put("setType", target.setType)
                target.targetWeightKg?.let { put("targetWeightKg", it) }
                target.repsMin?.let { put("repsMin", it) }
                target.repsMax?.let { put("repsMax", it) }
                target.rpe?.let { put("rpe", it) }
                target.restSeconds?.let { put("restSeconds", it) }
            }
        }))
    }
})

private fun List<ReconciledActivitySession>.toJsonArray(): JsonArray = JsonArray(map { session ->
    buildJsonObject {
        put("reconciliationKey", session.reconciliationKey)
        put("sourceRecordIds", JsonArray(session.sourceRecordIds.map(::JsonPrimitive)))
        put("activityType", session.activityType)
        put("category", session.category)
        put("startedAt", session.startedAt)
        put("endedAt", session.endedAt)
        put("durationMinutes", session.durationMinutes)
        session.caloriesKcal?.let { put("caloriesKcal", it) }
        session.distanceKm?.let { put("distanceKm", it) }
        session.averageHeartRateBpm?.let { put("averageHeartRateBpm", it) }
        session.maximumHeartRateBpm?.let { put("maximumHeartRateBpm", it) }
        session.primarySource?.let { put("primarySource", it) }
        put("sourcePackages", JsonArray(session.sourcePackages.map(::JsonPrimitive)))
    }
})
