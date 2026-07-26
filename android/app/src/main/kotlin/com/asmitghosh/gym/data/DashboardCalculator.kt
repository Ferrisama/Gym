package com.asmitghosh.gym.data

import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId

object DashboardCalculator {
    fun calculate(snapshot: GymSnapshot, date: LocalDate): DashboardSummary {
        val dayItems = snapshot.meals.filter { it.eatenOn == date.toString() }.flatMap { it.items }
        val weekStart = date.minusDays(6)
        val weekMeals = snapshot.meals.filter {
            val mealDate = LocalDate.parse(it.eatenOn)
            !mealDate.isBefore(weekStart) && !mealDate.isAfter(date)
        }
        val weekWorkouts = snapshot.workouts.filter {
            val workoutDate = LocalDate.parse(it.performedOn)
            !workoutDate.isBefore(weekStart) && !workoutDate.isAfter(date)
        }
        val dayActivities = snapshot.activitySessions.filter { it.localDate() == date }
        val weekActivities = snapshot.activitySessions.filter {
            val activityDate = it.localDate()
            !activityDate.isBefore(weekStart) && !activityDate.isAfter(date)
        }
        val progress = snapshot.workouts
            .sortedWith(compareByDescending<SavedWorkout> { it.performedOn }.thenByDescending { it.createdAt })
            .flatMap { workout -> workout.sets.map { workout.performedOn to it } }
            .groupBy { it.second.exerciseName.trim().lowercase() }
            .mapNotNull { (_, values) ->
                val weighted = values.filter { it.second.weightKg != null }
                val latest = weighted.firstOrNull() ?: return@mapNotNull null
                val previous = weighted.firstOrNull { it.first < latest.first }
                ExerciseProgress(
                    exerciseName = latest.second.exerciseName,
                    latestWeightKg = latest.second.weightKg,
                    previousWeightKg = previous?.second?.weightKg,
                )
            }
            .take(5)

        return DashboardSummary(
            date = date.toString(),
            caloriesKcal = dayItems.sumOf { it.caloriesKcal ?: 0.0 },
            proteinG = dayItems.sumOf { it.proteinG ?: 0.0 },
            carbsG = dayItems.sumOf { it.carbsG ?: 0.0 },
            fatG = dayItems.sumOf { it.fatG ?: 0.0 },
            activityCaloriesKcal = dayActivities.sumOf { it.caloriesKcal ?: 0.0 },
            trainingMinutes = dayActivities.sumOf { it.durationMinutes },
            weekCaloriesKcal = weekMeals.flatMap { it.items }.sumOf { it.caloriesKcal ?: 0.0 },
            weekProteinG = weekMeals.flatMap { it.items }.sumOf { it.proteinG ?: 0.0 },
            weekActivityCaloriesKcal = weekActivities.sumOf { it.caloriesKcal ?: 0.0 },
            weekTrainingMinutes = weekActivities.sumOf { it.durationMinutes },
            weekWorkoutCount = weekWorkouts.size,
            recentProgress = progress,
        )
    }

    private fun SavedActivitySession.localDate(): LocalDate {
        return Instant.parse(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
    }
}
