package com.asmitghosh.gym.parselog

import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class SaveParsedLogApiClientTest {

    @Test
    fun `maps workout into RPC parameters and decodes saved id`() = runTest {
        var captured: JsonObject? = null
        val repository = SaveParsedLogApiClient { parameters ->
            captured = parameters
            "\"6f97f03a-71b9-4f38-8070-58a38a63b17c\""
        }
        val request = SaveParsedLogRequest(
            logType = LogType.WORKOUT,
            date = "2026-07-26",
            rawText = "bench 4x8 70kg",
            result = ParseResult.Workout(
                sets = listOf(
                    ParsedSet("Bench press", 70.0, 8, 8.5, Confidence.CONFIDENT),
                ),
                notes = "working sets",
            ),
        )

        val result = repository.save(request)

        assertEquals(
            SaveParsedLogResult.Success("6f97f03a-71b9-4f38-8070-58a38a63b17c"),
            result,
        )
        assertEquals("workout", captured?.get("p_log_type")?.jsonPrimitive?.content)
        assertEquals("2026-07-26", captured?.get("p_date")?.jsonPrimitive?.content)
        val parsedSet = captured
            ?.get("p_result")?.jsonObject
            ?.get("sets")?.jsonArray
            ?.single()?.jsonObject
        assertEquals("Bench press", parsedSet?.get("exerciseName")?.jsonPrimitive?.content)
        assertEquals(70.0, parsedSet?.get("weightKg")?.jsonPrimitive?.double)
        assertEquals("confident", parsedSet?.get("confidence")?.jsonPrimitive?.content)
    }

    @Test
    fun `maps nullable meal fields into RPC parameters`() = runTest {
        var captured: JsonObject? = null
        val repository = SaveParsedLogApiClient {
            captured = it
            "\"saved-meal-id\""
        }

        repository.save(
            SaveParsedLogRequest(
                LogType.MEAL,
                "2026-07-26",
                "some dal",
                ParseResult.Meal(
                    mealType = null,
                    items = listOf(
                        ParsedMealItem(
                            "Dal",
                            "some",
                            null,
                            null,
                            null,
                            null,
                            Confidence.UNCERTAIN,
                        ),
                    ),
                ),
            ),
        )

        val resultObject = captured?.get("p_result")?.jsonObject
        assertEquals("uncertain", resultObject
            ?.get("items")?.jsonArray
            ?.single()?.jsonObject
            ?.get("confidence")?.jsonPrimitive?.content)
        assertEquals("null", resultObject?.get("mealType").toString())
    }

    @Test
    fun `maps RPC and network failures`() = runTest {
        val serverFailure = SaveParsedLogApiClient {
            throw SaveParsedLogHttpException(400, "invalid payload")
        }.save(sampleRequest())
        val networkFailure = SaveParsedLogApiClient {
            throw IOException("offline")
        }.save(sampleRequest())

        assertEquals(
            SaveParsedLogResult.Failure("Save failed (400): invalid payload"),
            serverFailure,
        )
        assertEquals(SaveParsedLogResult.Failure("Network error: offline"), networkFailure)
    }

    private fun sampleRequest(): SaveParsedLogRequest {
        return SaveParsedLogRequest(
            LogType.WORKOUT,
            "2026-07-26",
            "bench",
            ParseResult.Workout(
                listOf(ParsedSet("Bench", null, null, null, Confidence.UNCERTAIN)),
                null,
            ),
        )
    }
}
