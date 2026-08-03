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
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.asmitghosh.gym.AppViewModel
import com.asmitghosh.gym.data.DashboardCalculator
import com.asmitghosh.gym.ui.ScreenHeader
import com.asmitghosh.gym.ui.SectionLabel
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
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader(
            title = "Gym",
            subtitle = summary.date,
            modifier = Modifier.fillMaxWidth(),
            trailing = {
                if (state.isLoading) CircularProgressIndicator() else IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            },
        )
        state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.snapshot.profile?.activeGoal?.takeIf(String::isNotBlank)?.let {
            SummaryBand("Active goal", it, MaterialTheme.colorScheme.primaryContainer)
        }
        OutlinedButton(
            onClick = onHealthData,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(Icons.Default.Favorite, contentDescription = null)
            Text("Health data", modifier = Modifier.padding(start = 8.dp))
        }
        SectionLabel("Today")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Food", summary.caloriesKcal.roundToInt().toString(), "kcal", Icons.Default.Restaurant, Modifier.weight(1f))
            Metric("Protein", summary.proteinG.roundToInt().toString(), "g", Icons.AutoMirrored.Filled.TrendingUp, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Carbs", summary.carbsG.roundToInt().toString(), "g", Icons.Default.Restaurant, Modifier.weight(1f))
            Metric("Fat", summary.fatG.roundToInt().toString(), "g", Icons.Default.Restaurant, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric(
                "Activity",
                summary.activityCaloriesKcal.roundToInt().toString(),
                "kcal",
                Icons.Default.LocalFireDepartment,
                Modifier.weight(1f),
            )
            Metric("Training", summary.trainingMinutes.toString(), "min", Icons.Default.Timer, Modifier.weight(1f))
        }
        SectionLabel("Last 7 days")
        SummaryBand(
            "Nutrition",
            "${summary.weekCaloriesKcal.roundToInt()} kcal | ${summary.weekProteinG.roundToInt()} g protein",
            MaterialTheme.colorScheme.secondaryContainer,
        )
        SummaryBand(
            "Training",
            "${summary.weekTrainingMinutes} min | ${summary.weekActivityCaloriesKcal.roundToInt()} activity kcal | " +
                "${summary.weekWorkoutCount} detailed ${if (summary.weekWorkoutCount == 1) "workout" else "workouts"}",
            MaterialTheme.colorScheme.tertiaryContainer,
        )
        SectionLabel("AI coach")
        state.coachSummary?.let { coach ->
            SummaryBand("Weekly read", coach.weeklySummary)
            SummaryBand("Monthly read", coach.monthlySummary)
            SummaryBand("Today", coach.readiness, MaterialTheme.colorScheme.primaryContainer)
            if (coach.suggestions.isNotEmpty()) {
                SummaryBand("Suggestions", coach.suggestions.joinToString("\n"))
            }
            if (coach.cautions.isNotEmpty()) {
                SummaryBand("Cautions", coach.cautions.joinToString("\n"), MaterialTheme.colorScheme.errorContainer)
            }
        }
        state.coachErrorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = viewModel::refreshCoach,
            enabled = !state.isCoachLoading && !state.isLoading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (state.isCoachLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.padding(end = 8.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null)
            }
            Text(
                if (state.coachSummary == null) "Generate weekly and monthly summary" else "Refresh AI coach",
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (summary.recentProgress.isNotEmpty()) {
            SectionLabel("Exercise progress")
            summary.recentProgress.forEach { progress ->
                val previous = progress.previousWeightKg?.let { " | previous ${it.clean()} kg" }.orEmpty()
                SummaryBand(progress.exerciseName, "Latest ${progress.latestWeightKg?.clean()} kg$previous")
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, unit: String, icon: ImageVector, modifier: Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            Text("$value $unit", style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SummaryBand(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    Surface(Modifier.fillMaxWidth(), color = color, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

private fun Double.clean(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()
