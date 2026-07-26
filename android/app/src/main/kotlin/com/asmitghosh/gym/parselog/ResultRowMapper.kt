package com.asmitghosh.gym.parselog

data class ResultRow(
    val primaryText: String,
    val secondaryText: String,
    val isUncertain: Boolean,
)

fun ParseResult.toResultRows(): List<ResultRow> {
    return when (this) {
        is ParseResult.Workout -> sets.map { set ->
            ResultRow(
                primaryText = set.exerciseName,
                secondaryText = listOfNotNull(
                    set.weightKg?.let { "${formatNumber(it)} kg" },
                    set.reps?.let { "$it reps" },
                    set.rpe?.let { "RPE ${formatNumber(it)}" },
                ).joinToString(" | ").ifEmpty { "No details" },
                isUncertain = set.confidence == Confidence.UNCERTAIN,
            )
        }

        is ParseResult.Meal -> items.map { item ->
            ResultRow(
                primaryText = item.foodName,
                secondaryText = listOfNotNull(
                    item.quantityDescription.takeIf(String::isNotBlank),
                    item.caloriesKcal?.let { "${formatNumber(it)} kcal" },
                    item.proteinG?.let { "P ${formatNumber(it)} g" },
                    item.carbsG?.let { "C ${formatNumber(it)} g" },
                    item.fatG?.let { "F ${formatNumber(it)} g" },
                ).joinToString(" | ").ifEmpty { "No details" },
                isUncertain = item.confidence == Confidence.UNCERTAIN,
            )
        }
    }
}

private fun formatNumber(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
}
