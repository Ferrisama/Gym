package com.asmitghosh.gym.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.asmitghosh.gym.AppViewModel
import com.asmitghosh.gym.data.DashboardCalculator
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    onHealthData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    val summary = DashboardCalculator.calculate(state.snapshot, LocalDate.now())
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Dashboard", style = MaterialTheme.typography.headlineSmall)
                Text(summary.date, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.isLoading) CircularProgressIndicator() else IconButton(onClick = viewModel::refresh) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
            }
        }
        state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.snapshot.profile?.activeGoal?.takeIf(String::isNotBlank)?.let {
            SummaryBand("Active goal", it)
        }
        OutlinedButton(
            onClick = onHealthData,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(Icons.Default.Favorite, contentDescription = null)
            Text("Health data", modifier = Modifier.padding(start = 8.dp))
        }
        Text("Today", style = MaterialTheme.typography.titleLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Food", summary.caloriesKcal.roundToInt().toString(), "kcal", Modifier.weight(1f))
            Metric("Protein", summary.proteinG.roundToInt().toString(), "g", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Carbs", summary.carbsG.roundToInt().toString(), "g", Modifier.weight(1f))
            Metric("Fat", summary.fatG.roundToInt().toString(), "g", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric(
                "Activity",
                summary.activityCaloriesKcal.roundToInt().toString(),
                "kcal",
                Modifier.weight(1f),
            )
            Metric("Training", summary.trainingMinutes.toString(), "min", Modifier.weight(1f))
        }
        Text("Last 7 days", style = MaterialTheme.typography.titleLarge)
        SummaryBand(
            "Nutrition",
            "${summary.weekCaloriesKcal.roundToInt()} kcal | ${summary.weekProteinG.roundToInt()} g protein",
        )
        SummaryBand(
            "Training",
            "${summary.weekTrainingMinutes} min | ${summary.weekActivityCaloriesKcal.roundToInt()} activity kcal | " +
                "${summary.weekWorkoutCount} detailed ${if (summary.weekWorkoutCount == 1) "workout" else "workouts"}",
        )
        if (summary.recentProgress.isNotEmpty()) {
            Text("Exercise progress", style = MaterialTheme.typography.titleLarge)
            summary.recentProgress.forEach { progress ->
                val previous = progress.previousWeightKg?.let { " | previous ${it.clean()} kg" }.orEmpty()
                SummaryBand(progress.exerciseName, "Latest ${progress.latestWeightKg?.clean()} kg$previous")
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, unit: String, modifier: Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text("$value $unit", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SummaryBand(label: String, value: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private fun Double.clean(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()
