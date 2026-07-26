package com.asmitghosh.gym.data

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthActivityReconcilerTest {
    @Test
    fun `overlapping same-type records from different providers become one session`() {
        val nothing = activity(
            id = "nothing-1",
            source = "com.nothing.smartcenter",
            start = "2026-07-24T06:00:00Z",
            end = "2026-07-24T06:30:00Z",
            calories = 180.0,
            heartRate = 132.0,
        )
        val fit = activity(
            id = "fit-1",
            source = "com.google.android.apps.fitness",
            start = "2026-07-24T06:01:00Z",
            end = "2026-07-24T06:31:00Z",
            distance = 2.5,
        )

        val result = HealthActivityReconciler.reconcile(listOf(nothing, fit))

        assertEquals(1, result.size)
        assertEquals(listOf("fit-1", "nothing-1"), result.single().sourceRecordIds)
        assertEquals(180.0, result.single().caloriesKcal)
        assertEquals(2.5, result.single().distanceKm)
        assertEquals(132, result.single().averageHeartRateBpm)
        assertEquals(2, result.single().sourcePackages.size)
    }

    @Test
    fun `same-provider records remain separate even when they overlap`() {
        val first = activity("first", "fit", "2026-07-24T06:00:00Z", "2026-07-24T06:30:00Z")
        val second = activity("second", "fit", "2026-07-24T06:01:00Z", "2026-07-24T06:31:00Z")

        val result = HealthActivityReconciler.reconcile(listOf(first, second))

        assertEquals(2, result.size)
        assertNotEquals(result[0].reconciliationKey, result[1].reconciliationKey)
    }

    @Test
    fun `different activity types remain separate`() {
        val walking = activity("walk", "nothing", "2026-07-24T06:00:00Z", "2026-07-24T06:30:00Z")
        val cycling = activity(
            "cycle", "fit", "2026-07-24T06:00:00Z", "2026-07-24T06:30:00Z",
            type = "Stationary cycling",
        )

        val result = HealthActivityReconciler.reconcile(listOf(walking, cycling))

        assertEquals(2, result.size)
        assertTrue(result.map { it.category }.all { it == "cardio" })
    }

    private fun activity(
        id: String,
        source: String,
        start: String,
        end: String,
        type: String = "Walking",
        calories: Double? = null,
        distance: Double? = null,
        heartRate: Double? = null,
    ) = SavedHealthActivity(
        id = "db-$id",
        sourceRecordId = id,
        recordType = "exercise_session",
        activityType = type,
        startedAt = start,
        endedAt = end,
        value = buildJsonObject {
            put("durationMinutes", 30)
            calories?.let { put("totalCaloriesKcal", it) }
            distance?.let { put("distanceKm", it) }
            heartRate?.let { put("averageHeartRateBpm", it) }
        },
        dataOrigin = source,
        createdAt = end,
    )
}
