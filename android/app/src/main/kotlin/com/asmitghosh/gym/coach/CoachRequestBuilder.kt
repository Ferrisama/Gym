package com.asmitghosh.gym.coach

import com.asmitghosh.gym.data.GymSnapshot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object CoachRequestBuilder {
    fun build(snapshot: GymSnapshot, today: LocalDate): CoachRequest {
        return CoachRequest(
            generatedOn = today.toString(),
            activeGoal = snapshot.profile?.activeGoal,
            week = snapshot.periodStats(today.minusDays(6), today),
            month = snapshot.periodStats(today.minusDays(29), today),
            recentProgress = snapshot.workouts
                .sortedWith(compareByDescending<com.asmitghosh.gym.data.SavedWorkout> { it.performedOn }
                    .thenByDescending { it.createdAt })
                .flatMap { workout -> workout.sets.map { workout.performedOn to it } }
                .groupBy { it.second.exerciseName.trim().lowercase() }
                .mapNotNull { (_, values) ->
                    val weighted = values.filter { it.second.weightKg != null }
                    val latest = weighted.firstOrNull() ?: return@mapNotNull null
                    val previous = weighted.firstOrNull { it.first < latest.first }
                    CoachExerciseProgress(
                        exerciseName = latest.second.exerciseName,
                        latestWeightKg = latest.second.weightKg,
                        previousWeightKg = previous?.second?.weightKg,
                    )
                }
                .take(8),
        )
    }

    private fun GymSnapshot.periodStats(start: LocalDate, end: LocalDate): CoachPeriodStats {
        val meals = meals.filter {
            val date = LocalDate.parse(it.eatenOn)
            !date.isBefore(start) && !date.isAfter(end)
        }
        val workouts = workouts.filter {
            val date = LocalDate.parse(it.performedOn)
            !date.isBefore(start) && !date.isAfter(end)
        }
        val activities = activitySessions.filter {
            val date = Instant.parse(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
            !date.isBefore(start) && !date.isAfter(end)
        }
        val mealItems = meals.flatMap { it.items }
        return CoachPeriodStats(
            days = ChronoUnit.DAYS.between(start, end).toInt() + 1,
            caloriesConsumedKcal = mealItems.sumOf { it.caloriesKcal ?: 0.0 },
            caloriesBurnedKcal = activities.sumOf { it.caloriesKcal ?: 0.0 },
            proteinG = mealItems.sumOf { it.proteinG ?: 0.0 },
            trainingMinutes = activities.sumOf { it.durationMinutes },
            workoutCount = workouts.size,
        )
    }
}
