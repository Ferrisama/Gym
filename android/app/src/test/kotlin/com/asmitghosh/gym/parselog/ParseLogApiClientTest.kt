package com.asmitghosh.gym.parselog

import java.io.IOException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseLogApiClientTest {

    @Test
    fun `encodes request and decodes workout response`() = runTest {
        var capturedBody: JsonObject? = null
        val client = ParseLogApiClient { body ->
            capturedBody = body
            """{"logType":"workout","sets":[{"exerciseName":"Bench press","weightKg":70,"reps":8,"rpe":8.5,"confidence":"confident"}],"notes":"four working sets"}"""
        }

        val result = client.parse(
            ParseLogRequest(LogType.WORKOUT, "bench 4x8 70kg", "2026-07-26"),
        )

        assertEquals("workout", capturedBody?.get("logType")?.jsonPrimitive?.content)
        assertEquals("bench 4x8 70kg", capturedBody?.get("rawText")?.jsonPrimitive?.content)
        assertEquals("2026-07-26", capturedBody?.get("date")?.jsonPrimitive?.content)
        assertTrue(result is ParseLogResult.Success)
        val workout = (result as ParseLogResult.Success).result as ParseResult.Workout
        assertEquals("Bench press", workout.sets.single().exerciseName)
        assertEquals(Confidence.CONFIDENT, workout.sets.single().confidence)
        assertEquals("four working sets", workout.notes)
    }

    @Test
    fun `decodes meal response with nullable macros`() = runTest {
        val client = ParseLogApiClient {
            """{"logType":"meal","mealType":"lunch","items":[{"foodName":"Dal","quantityDescription":"one bowl","caloriesKcal":220,"proteinG":12,"carbsG":34,"fatG":4,"confidence":"uncertain"},{"foodName":"Rice","quantityDescription":"some rice","caloriesKcal":null,"proteinG":null,"carbsG":null,"fatG":null,"confidence":"uncertain"}]}"""
        }

        val result = client.parse(
            ParseLogRequest(LogType.MEAL, "dal and some rice", "2026-07-26"),
        )

        val meal = (result as ParseLogResult.Success).result as ParseResult.Meal
        assertEquals("lunch", meal.mealType)
        assertEquals(2, meal.items.size)
        assertEquals(null, meal.items[1].caloriesKcal)
        assertEquals(Confidence.UNCERTAIN, meal.items[1].confidence)
    }

    @Test
    fun `maps Edge Function HTTP errors`() = runTest {
        val client = ParseLogApiClient {
            throw ParseLogHttpException(502, "Anthropic API error")
        }

        val result = client.parse(
            ParseLogRequest(LogType.WORKOUT, "bench", "2026-07-26"),
        )

        assertEquals(
            ParseLogResult.Failure("Parsing failed (502): Anthropic API error"),
            result,
        )
    }

    @Test
    fun `maps connectivity failures without losing the cause`() = runTest {
        val client = ParseLogApiClient { throw IOException("no connectivity") }

        val result = client.parse(
            ParseLogRequest(LogType.WORKOUT, "bench", "2026-07-26"),
        )

        assertEquals(ParseLogResult.Failure("Network error: no connectivity"), result)
    }

    @Test
    fun `reports malformed function responses separately from network errors`() = runTest {
        val client = ParseLogApiClient { "not-json" }

        val result = client.parse(
            ParseLogRequest(LogType.MEAL, "dal", "2026-07-26"),
        )

        assertEquals(ParseLogResult.Failure("Invalid response from parser"), result)
    }
}
