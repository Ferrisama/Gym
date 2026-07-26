package com.asmitghosh.gym.data

import com.asmitghosh.gym.parselog.Confidence
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardCalculatorTest {
    @Test
    fun `calculates daily weekly and progression summaries`() {
        val snapshot = GymSnapshot(
            meals = listOf(
                meal("m1", "2026-07-26", 500.0, 30.0, 60.0, 15.0),
                meal("m2", "2026-07-20", 700.0, 40.0, 80.0, 20.0),
                meal("old", "2026-07-19", 900.0, 50.0, 90.0, 25.0),
            ),
            workouts = listOf(
                workout("w2", "2026-07-26", 75.0),
                workout("w1", "2026-07-22", 70.0),
            ),
            activitySessions = listOf(
                activity("a1", "2026-07-26T06:00:00Z", 240.0, 30),
                activity("a2", "2026-07-20T06:00:00Z", 180.0, 20),
            ),
        )

        val summary = DashboardCalculator.calculate(snapshot, LocalDate.parse("2026-07-26"))

        assertEquals(500.0, summary.caloriesKcal, 0.01)
        assertEquals(30.0, summary.proteinG, 0.01)
        assertEquals(1200.0, summary.weekCaloriesKcal, 0.01)
        assertEquals(240.0, summary.activityCaloriesKcal, 0.01)
        assertEquals(30, summary.trainingMinutes)
        assertEquals(420.0, summary.weekActivityCaloriesKcal, 0.01)
        assertEquals(50, summary.weekTrainingMinutes)
        assertEquals(2, summary.weekWorkoutCount)
        assertEquals(75.0, summary.recentProgress.single().latestWeightKg!!, 0.01)
        assertEquals(70.0, summary.recentProgress.single().previousWeightKg!!, 0.01)
    }

    private fun meal(id: String, date: String, kcal: Double, protein: Double, carbs: Double, fat: Double) =
        SavedMeal(
            id, date, "lunch", null, "$date T12", listOf(
                SavedMealItem("dal", "1 bowl", kcal, protein, carbs, fat, Confidence.CONFIDENT),
            ),
        )

    private fun workout(id: String, date: String, weight: Double) = SavedWorkout(
        id, date, null, null, "$date T18", listOf(
            SavedSet("Bench press", weight, 8, null, Confidence.CONFIDENT),
        ),
    )

    private fun activity(id: String, start: String, calories: Double, minutes: Int) =
        SavedActivitySession(
            id = id,
            reconciliationKey = "key-$id",
            activityType = "Walking",
            category = "cardio",
            startedAt = start,
            endedAt = start,
            durationMinutes = minutes,
            caloriesKcal = calories,
            sourceKind = "health_connect",
            createdAt = start,
        )
}
