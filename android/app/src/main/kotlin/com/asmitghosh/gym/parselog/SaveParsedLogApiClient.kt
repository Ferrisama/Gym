package com.asmitghosh.gym.parselog

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val saveParsedLogJson = Json { ignoreUnknownKeys = true }

data class SaveParsedLogRequest(
    val logType: LogType,
    val date: String,
    val rawText: String,
    val result: ParseResult,
)

sealed interface SaveParsedLogResult {
    data class Success(val savedId: String) : SaveParsedLogResult
    data class Failure(val message: String) : SaveParsedLogResult
}

fun interface ParsedLogRepository {
    suspend fun save(request: SaveParsedLogRequest): SaveParsedLogResult
}

class SaveParsedLogHttpException(
    val statusCode: Int,
    message: String,
) : Exception(message)

class SaveParsedLogApiClient(
    private val invokeRpc: suspend (parameters: JsonObject) -> String,
) : ParsedLogRepository {

    override suspend fun save(request: SaveParsedLogRequest): SaveParsedLogResult {
        val parameters = buildJsonObject {
            put("p_log_type", request.logType.wireValue)
            put("p_date", request.date)
            put("p_raw_text", request.rawText)
            put("p_result", request.result.toJsonObject())
        }

        return try {
            val responseText = invokeRpc(parameters)
            SaveParsedLogResult.Success(
                savedId = saveParsedLogJson.decodeFromString<String>(responseText),
            )
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: SaveParsedLogHttpException) {
            SaveParsedLogResult.Failure(
                "Save failed (${exception.statusCode}): ${exception.message}",
            )
        } catch (exception: SerializationException) {
            SaveParsedLogResult.Failure("Invalid response from database")
        } catch (exception: IOException) {
            SaveParsedLogResult.Failure("Network error: ${exception.message ?: "unknown"}")
        } catch (exception: Exception) {
            SaveParsedLogResult.Failure("Save failed: ${exception.message ?: "unknown"}")
        }
    }
}

internal fun ParseResult.toJsonObject(): JsonObject {
    return when (this) {
        is ParseResult.Workout -> buildJsonObject {
            put("notes", notes?.let(::JsonPrimitive) ?: JsonNull)
            put(
                "sets",
                JsonArray(sets.map { set ->
                    buildJsonObject {
                        put("exerciseName", set.exerciseName)
                        putNullableNumber("weightKg", set.weightKg)
                        put("reps", set.reps?.let(::JsonPrimitive) ?: JsonNull)
                        putNullableNumber("rpe", set.rpe)
                        put("confidence", set.confidence.wireValue())
                    }
                }),
            )
        }

        is ParseResult.Meal -> buildJsonObject {
            put("mealType", mealType?.let(::JsonPrimitive) ?: JsonNull)
            put(
                "items",
                JsonArray(items.map { item ->
                    buildJsonObject {
                        put("foodName", item.foodName)
                        put("quantityDescription", item.quantityDescription)
                        putNullableNumber("caloriesKcal", item.caloriesKcal)
                        putNullableNumber("proteinG", item.proteinG)
                        putNullableNumber("carbsG", item.carbsG)
                        putNullableNumber("fatG", item.fatG)
                        put("confidence", item.confidence.wireValue())
                    }
                }),
            )
        }
    }
}

private fun kotlinx.serialization.json.JsonObjectBuilder.putNullableNumber(
    key: String,
    value: Double?,
) {
    put(key, value?.let(::JsonPrimitive) ?: JsonNull)
}

private fun Confidence.wireValue(): String {
    return when (this) {
        Confidence.CONFIDENT -> "confident"
        Confidence.UNCERTAIN -> "uncertain"
    }
}
