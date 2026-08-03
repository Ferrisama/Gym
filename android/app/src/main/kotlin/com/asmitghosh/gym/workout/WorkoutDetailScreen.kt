package com.asmitghosh.gym.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.asmitghosh.gym.data.SavedActivitySession
import com.asmitghosh.gym.data.SavedSet
import com.asmitghosh.gym.health.sourceDisplayName
import com.asmitghosh.gym.data.TimelineEntry
import com.asmitghosh.gym.data.WorkoutRoutine
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun WorkoutDetailScreen(
    workoutEntry: TimelineEntry.Workout?,
    routine: WorkoutRoutine?,
    enabled: Boolean,
    onBack: () -> Unit,
    onEdit: (TimelineEntry.Workout) -> Unit,
    onRepeat: (TimelineEntry.Workout) -> Unit,
    onStartRoutine: (WorkoutRoutine) -> Unit,
    onUnlinkActivity: (String) -> Unit,
) {
    val entry = workoutEntry
    if (entry == null) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Workout unavailable", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back")
            }
        }
        return
    }

    val workout = entry.value
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.headlineSmall)
                Text(workout.performedOn, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        routine?.let {
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FitnessCenter, contentDescription = null)
                        Text("From ${it.name}", modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "${workout.sets.size} performed sets | ${it.exercises.sumOf { exercise -> exercise.setTargets.size }} planned sets",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        SummarySection(workout.startedAt, workout.endedAt, entry.activity)

        workout.notes?.takeIf(String::isNotBlank)?.let {
            DetailCard("Notes", it)
        }

        Text("Sets", style = MaterialTheme.typography.titleLarge)
        workout.sets.groupBy { it.exerciseName }.forEach { (exerciseName, sets) ->
            ExerciseSets(exerciseName, sets)
        }

        entry.activity?.let { activity ->
            HealthMetrics(
                activity = activity,
                enabled = enabled,
                onUnlink = { onUnlinkActivity(workout.id) },
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { onEdit(entry) },
                enabled = enabled,
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                Icon(Icons.Default.Edit, contentDescription = null)
                Text("Edit", modifier = Modifier.padding(start = 8.dp))
            }
            OutlinedButton(
                onClick = { onRepeat(entry) },
                enabled = enabled,
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                Icon(Icons.Default.Replay, contentDescription = null)
                Text("Repeat", modifier = Modifier.padding(start = 8.dp))
            }
        }

        routine?.let {
            Button(
                onClick = { onStartRoutine(it) },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("Start ${it.name}", modifier = Modifier.padding(start = 8.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun SummarySection(startedAt: String?, endedAt: String?, activity: SavedActivitySession?) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Session", style = MaterialTheme.typography.titleMedium)
            Text(
                listOfNotNull(
                    startedAt?.let { "Start ${it.displayTime()}" },
                    endedAt?.let { "End ${it.displayTime()}" },
                    activity?.let { "${it.durationMinutes} min" },
                    activity?.caloriesKcal?.let { "${it.clean()} kcal" },
                ).ifEmpty { listOf("No timing recorded") }.joinToString(" | "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DetailCard(title: String, body: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExerciseSets(exerciseName: String, sets: List<SavedSet>) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(exerciseName, style = MaterialTheme.typography.titleMedium)
            sets.forEachIndexed { index, set ->
                Text(
                    "Set ${index + 1}: ${set.weightKg.clean()} kg x ${set.reps ?: "-"}" +
                        set.rpe?.let { " | RPE ${it.clean()}" }.orEmpty(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HealthMetrics(
    activity: SavedActivitySession,
    enabled: Boolean,
    onUnlink: () -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Health Connect", style = MaterialTheme.typography.titleMedium)
            Text(activity.activityType, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                listOfNotNull(
                    "${activity.durationMinutes} min",
                    activity.caloriesKcal?.let { "${it.clean()} kcal" },
                    activity.averageHeartRateBpm?.let { "$it bpm avg" },
                    activity.maximumHeartRateBpm?.let { "$it bpm max" },
                    activity.distanceKm?.takeIf { it > 0.0 }?.let { "${it.clean()} km" },
                ).joinToString(" | "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                activity.sourcePackages.ifEmpty { listOfNotNull(activity.primarySource) }
                    .ifEmpty { listOf("Health Connect") }
                    .joinToString(" + ") { it.sourceDisplayName() },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onUnlink, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                Text("Unlink sensor session")
            }
        }
    }
}

private fun String.displayTime(): String = runCatching {
    Instant.parse(this)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrElse { this }

private fun Double?.clean(): String = when (this) {
    null -> "-"
    else -> if (this % 1.0 == 0.0) toInt().toString() else toString()
}
