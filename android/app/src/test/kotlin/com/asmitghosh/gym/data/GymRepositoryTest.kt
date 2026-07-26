package com.asmitghosh.gym.data

import com.asmitghosh.gym.parselog.LogType
import com.asmitghosh.gym.parselog.ParseResult
import com.asmitghosh.gym.parselog.ParsedSet
import com.asmitghosh.gym.parselog.Confidence
import com.asmitghosh.gym.health.HealthSessionImport
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GymRepositoryTest {
    @Test
    fun `snapshot response decodes and orders a unified timeline`() = runTest {
        val repository = RpcGymRepository { function, _ ->
            when (function) {
                "get_activity_sessions" -> """[{"id":"h1","reconciliationKey":"key-1","activityType":"Running","category":"cardio","startedAt":"2026-07-26T07:00:00Z","endedAt":"2026-07-26T07:30:00Z","durationMinutes":30,"sourcePackages":["com.nothing.smartcenter"],"sourceKind":"health_connect","createdAt":"2026-07-26T07:05:00Z"}]"""
                "get_gym_equipment" -> """["bench","dumbbells"]"""
                else -> {
                    assertEquals("get_gym_snapshot", function)
                    """{
              "profile":{"activeGoal":"Build strength"},
              "workouts":[{"id":"w1","performedOn":"2026-07-25","createdAt":"2026-07-25T18:00:00Z","sets":[{"exerciseName":"Squat","weightKg":100,"reps":5,"confidence":"confident"}]}],
              "meals":[{"id":"m1","eatenOn":"2026-07-26","mealType":"lunch","createdAt":"2026-07-26T12:00:00Z","items":[{"foodName":"Dal","quantityDescription":"1 bowl","caloriesKcal":200,"confidence":"uncertain"}]}]
            }"""
                }
            }
        }

        val result = repository.loadSnapshot() as GymResult.Success

        assertEquals("Build strength", result.value.profile?.activeGoal)
        assertEquals(LogType.MEAL, result.value.timeline().first().logType)
        assertEquals("Running", result.value.timeline()[1].title)
        assertEquals(listOf("bench", "dumbbells"), result.value.gymEquipment)
    }

    @Test
    fun `update sends identity and corrected structured values`() = runTest {
        var function = ""
        var parameters = JsonObject(emptyMap())
        val repository = RpcGymRepository { calledFunction, calledParameters ->
            function = calledFunction
            parameters = calledParameters
            ""
        }
        val input = UpdateLogInput(
            id = "workout-id",
            logType = LogType.WORKOUT,
            date = "2026-07-26",
            rawText = "bench",
            result = ParseResult.Workout(
                listOf(ParsedSet("Bench press", 72.5, 8, 8.0, Confidence.CONFIDENT)), null,
            ),
        )

        assertTrue(repository.updateLog(input) is GymResult.Success)
        assertEquals("update_parsed_log", function)
        assertEquals("\"workout-id\"", parameters["p_id"].toString())
        assertEquals("72.5", parameters["p_result"].toString().substringAfter("weightKg\":").substringBefore(','))
    }

    @Test
    fun `health import sends stable identity and summary metrics`() = runTest {
        val calls = mutableListOf<Pair<String, JsonObject>>()
        val repository = RpcGymRepository { calledFunction, calledParameters ->
            calls += calledFunction to calledParameters
            when (calledFunction) {
                "get_health_activities" -> """[{"id":"h1","sourceRecordId":"hc-record-1","recordType":"exercise_session","activityType":"Running","startedAt":"2026-07-25T06:00:00Z","endedAt":"2026-07-25T06:30:00Z","value":{"durationMinutes":30,"distanceKm":5.0,"totalCaloriesKcal":360.0,"averageHeartRateBpm":145,"maximumHeartRateBpm":172},"dataOrigin":"com.nothing.smartcenter","createdAt":"2026-07-25T06:31:00Z"}]"""
                else -> "1"
            }
        }
        val activity = HealthSessionImport(
            sourceRecordId = "hc-record-1",
            activityType = "Running",
            startedAt = "2026-07-25T06:00:00Z",
            endedAt = "2026-07-25T06:30:00Z",
            durationMinutes = 30,
            distanceKm = 5.0,
            totalCaloriesKcal = 360.0,
            averageHeartRateBpm = 145,
            maximumHeartRateBpm = 172,
            averageSpeedKph = 10.0,
            dataOrigin = "com.nothing.smartcenter",
            sourceDevice = "Nothing Watch",
            lastModifiedAt = "2026-07-25T06:31:00Z",
        )

        val result = repository.importHealthActivities(listOf(activity))

        assertEquals(GymResult.Success(1), result)
        assertEquals(
            listOf(
                "import_health_connect_activities",
                "get_health_activities",
                "save_reconciled_activity_sessions",
            ),
            calls.map { it.first },
        )
        val saved = calls.last().second.toString()
        assertTrue(saved.contains("hc-record-1"))
        assertTrue(saved.contains("\"distanceKm\":5.0"))
    }

    @Test
    fun `gym equipment save sends sorted stable keys`() = runTest {
        var parameters = JsonObject(emptyMap())
        val repository = RpcGymRepository { function, calledParameters ->
            assertEquals("save_gym_equipment", function)
            parameters = calledParameters
            "2"
        }

        val result = repository.saveGymEquipment(setOf("dumbbells", "bench"))

        assertTrue(result is GymResult.Success)
        assertEquals("[\"bench\",\"dumbbells\"]", parameters["p_equipment_keys"].toString())
    }
}
