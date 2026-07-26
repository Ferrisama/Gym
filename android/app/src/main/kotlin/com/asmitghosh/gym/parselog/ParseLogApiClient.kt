package com.asmitghosh.gym.parselog

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private val parseLogJson = Json { ignoreUnknownKeys = true }

fun interface ParseLogService {
    suspend fun parse(request: ParseLogRequest): ParseLogResult
}

class ParseLogApiClient(
    private val invokeFunction: suspend (requestBody: JsonObject) -> String,
) : ParseLogService {

    override suspend fun parse(request: ParseLogRequest): ParseLogResult {
        val requestBody = buildJsonObject {
            put("logType", request.logType.wireValue)
            put("rawText", request.rawText)
            put("date", request.date)
        }

        return try {
            val responseText = invokeFunction(requestBody)
            ParseLogResult.Success(decodeResult(request.logType, responseText))
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: ParseLogHttpException) {
            ParseLogResult.Failure(
                "Parsing failed (${exception.statusCode}): ${exception.message}",
            )
        } catch (exception: SerializationException) {
            ParseLogResult.Failure("Invalid response from parser")
        } catch (exception: IOException) {
            ParseLogResult.Failure("Network error: ${exception.message ?: "unknown"}")
        } catch (exception: Exception) {
            ParseLogResult.Failure("Parsing failed: ${exception.message ?: "unknown"}")
        }
    }

    private fun decodeResult(logType: LogType, responseText: String): ParseResult {
        return when (logType) {
            LogType.WORKOUT -> {
                val dto = parseLogJson.decodeFromString<WorkoutResultDto>(responseText)
                ParseResult.Workout(
                    sets = dto.sets.map { set ->
                        ParsedSet(
                            exerciseName = set.exerciseName,
                            weightKg = set.weightKg,
                            reps = set.reps,
                            rpe = set.rpe,
                            confidence = set.confidence,
                        )
                    },
                    notes = dto.notes,
                )
            }

            LogType.MEAL -> {
                val dto = parseLogJson.decodeFromString<MealResultDto>(responseText)
                ParseResult.Meal(
                    mealType = dto.mealType,
                    items = dto.items.map { item ->
                        ParsedMealItem(
                            foodName = item.foodName,
                            quantityDescription = item.quantityDescription,
                            caloriesKcal = item.caloriesKcal,
                            proteinG = item.proteinG,
                            carbsG = item.carbsG,
                            fatG = item.fatG,
                            confidence = item.confidence,
                        )
                    },
                )
            }
        }
    }
}
