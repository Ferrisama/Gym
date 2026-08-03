package com.asmitghosh.gym.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.asmitghosh.gym.data.SavedSet
import com.asmitghosh.gym.data.SavedActivitySession
import com.asmitghosh.gym.data.SavedWorkout
import com.asmitghosh.gym.parselog.Confidence
import com.asmitghosh.gym.parselog.LogEntryViewModel
import com.asmitghosh.gym.parselog.ParseResult
import com.asmitghosh.gym.parselog.ParsedSet
import com.asmitghosh.gym.ui.ScreenHeader
import com.asmitghosh.gym.ui.SectionLabel
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@Composable
fun ActiveWorkoutScreen(
    viewModel: LogEntryViewModel,
    previousWorkouts: List<SavedWorkout>,
    activitySessions: List<SavedActivitySession>,
    onCancel: () -> Unit,
    onFinished: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val workout = state.parseResult as? ParseResult.Workout
    var completedIndices by remember { mutableStateOf(emptySet<Int>()) }
    val candidates = remember(
        activitySessions,
        state.date,
        state.startTime,
        state.endTime,
        state.pendingActivitySessionId,
    ) {
        activitySessions.matchCandidates(
            date = state.date,
            startTime = state.startTime,
            endTime = state.endTime,
        )
    }

    LaunchedEffect(state.confirmed) {
        if (state.confirmed) onFinished()
    }
    LaunchedEffect(workout?.sets?.size) {
        val size = workout?.sets?.size ?: 0
        completedIndices = completedIndices.filter { it < size }.toSet()
    }
    LaunchedEffect(candidates.map { it.id }) {
        if (state.pendingActivitySessionId == null && candidates.size == 1) {
            viewModel.onActivitySessionSelected(candidates.single().id)
        }
    }
    BackHandler(enabled = !state.isSaving) {
        viewModel.onDiscardResult()
        onCancel()
    }

    if (workout == null) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("No active workout", style = MaterialTheme.typography.headlineSmall)
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text("Back")
            }
        }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader(
            title = state.rawText.ifBlank { "Active workout" },
            subtitle = "${completedIndices.size}/${workout.sets.size} sets complete",
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.startTime,
                onValueChange = viewModel::onStartTimeChange,
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f),
                label = { Text("Start") },
                singleLine = true,
            )
            OutlinedTextField(
                value = state.endTime,
                onValueChange = viewModel::onEndTimeChange,
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f),
                label = { Text("Finish") },
                singleLine = true,
            )
        }

        SensorMatchPicker(
            candidates = candidates,
            selectedId = state.pendingActivitySessionId,
            enabled = !state.isSaving,
            onSelected = viewModel::onActivitySessionSelected,
        )

        SectionLabel("Exercises")
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            groupedSets(workout.sets).forEach { group ->
                item(key = "exercise-${group.name}-${group.indexes.firstOrNull()}") {
                    ExerciseSection(
                        group = group,
                        previous = previousWorkouts.latestSetFor(group.name),
                        enabled = !state.isSaving,
                        completedIndices = completedIndices,
                        onCompletedChange = { index, checked ->
                            completedIndices = if (checked) completedIndices + index else completedIndices - index
                        },
                        onSetChange = viewModel::updateWorkoutSet,
                        onDuplicate = viewModel::duplicateWorkoutSet,
                        onAddAfter = viewModel::addWorkoutSetAfter,
                        onRemove = viewModel::removeWorkoutSet,
                    )
                }
            }
            item {
                OutlinedButton(
                    onClick = viewModel::addWorkoutSet,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Add exercise set", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }

        state.saveErrorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = {
                    viewModel.onDiscardResult()
                    onCancel()
                },
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text("Cancel") }
            Button(
                onClick = viewModel::finishWorkoutNow,
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.padding(4.dp))
                }
                Text(if (state.isSaving) "Saving" else "Finish")
            }
        }
    }
}

@Composable
private fun SensorMatchPicker(
    candidates: List<SavedActivitySession>,
    selectedId: String?,
    enabled: Boolean,
    onSelected: (String?) -> Unit,
) {
    if (candidates.isEmpty()) {
        Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Sensor session", style = MaterialTheme.typography.titleMedium)
                Text(
                    "No unlinked Health Connect strength session matches this time window",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        return
    }

    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sensor session", style = MaterialTheme.typography.titleMedium)
            candidates.forEach { activity ->
                val selected = selectedId == activity.id
                OutlinedButton(
                    onClick = { onSelected(if (selected) null else activity.id) },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        (if (selected) "Linked: " else "Link: ") +
                            "${activity.activityType} | ${activity.durationMinutes} min" +
                            activity.caloriesKcal?.let { " | ${it.clean()} kcal" }.orEmpty() +
                            " | ${activity.startedAt.displayTime()}",
                    )
                }
            }
            TextButton(
                onClick = { onSelected(null) },
                enabled = enabled && selectedId != null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save without sensor data") }
        }
    }
}

@Composable
private fun ExerciseSection(
    group: ExerciseSetGroup,
    previous: SavedSet?,
    enabled: Boolean,
    completedIndices: Set<Int>,
    onCompletedChange: (Int, Boolean) -> Unit,
    onSetChange: (Int, ParsedSet) -> Unit,
    onDuplicate: (Int) -> Unit,
    onAddAfter: (Int, ParsedSet) -> Unit,
    onRemove: (Int) -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(group.name, style = MaterialTheme.typography.titleMedium)
            previous?.let {
                Text(
                    "Previous ${it.weightKg.clean()} kg x ${it.reps ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            group.indexes.forEachIndexed { position, setIndex ->
                WorkoutSetRow(
                    label = position + 1,
                    index = setIndex,
                    set = group.sets[position],
                    enabled = enabled,
                    completed = setIndex in completedIndices,
                    canRemove = group.indexes.size > 1,
                    onCompletedChange = onCompletedChange,
                    onSetChange = onSetChange,
                    onDuplicate = onDuplicate,
                    onRemove = onRemove,
                )
            }
            TextButton(
                onClick = {
                    val lastIndex = group.indexes.last()
                    onAddAfter(lastIndex, group.sets.last())
                },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Add set") }
        }
    }
}

@Composable
private fun WorkoutSetRow(
    label: Int,
    index: Int,
    set: ParsedSet,
    enabled: Boolean,
    completed: Boolean,
    canRemove: Boolean,
    onCompletedChange: (Int, Boolean) -> Unit,
    onSetChange: (Int, ParsedSet) -> Unit,
    onDuplicate: (Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = completed,
                onCheckedChange = { onCompletedChange(index, it) },
                enabled = enabled,
            )
            Text("Set $label", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = { onDuplicate(index) }, enabled = enabled) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate set")
            }
            if (canRemove) {
                IconButton(onClick = { onRemove(index) }, enabled = enabled) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove set")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Weight", set.weightKg?.clean().orEmpty(), enabled, Modifier.weight(1f)) {
                onSetChange(index, set.copy(weightKg = it.toDoubleOrNull(), confidence = Confidence.CONFIDENT))
            }
            NumberField("Reps", set.reps?.toString().orEmpty(), enabled, Modifier.weight(1f)) {
                onSetChange(index, set.copy(reps = it.toIntOrNull(), confidence = Confidence.CONFIDENT))
            }
            NumberField("RPE", set.rpe?.clean().orEmpty(), enabled, Modifier.weight(1f)) {
                onSetChange(index, set.copy(rpe = it.toDoubleOrNull(), confidence = Confidence.CONFIDENT))
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    enabled: Boolean,
    modifier: Modifier,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        enabled = enabled,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

private data class ExerciseSetGroup(
    val name: String,
    val indexes: List<Int>,
    val sets: List<ParsedSet>,
)

private fun groupedSets(sets: List<ParsedSet>): List<ExerciseSetGroup> {
    return sets.withIndex()
        .groupBy { it.value.exerciseName.ifBlank { "Unassigned exercise" } }
        .map { (name, indexedSets) ->
            ExerciseSetGroup(
                name = name,
                indexes = indexedSets.map { it.index },
                sets = indexedSets.map { it.value },
            )
        }
}

private fun List<SavedWorkout>.latestSetFor(exerciseName: String): SavedSet? {
    return sortedWith(compareByDescending<SavedWorkout> { it.performedOn }.thenByDescending { it.createdAt })
        .asSequence()
        .flatMap { it.sets.asSequence() }
        .firstOrNull { it.exerciseName.equals(exerciseName, ignoreCase = true) }
}

private fun List<SavedActivitySession>.matchCandidates(
    date: String,
    startTime: String,
    endTime: String,
): List<SavedActivitySession> {
    val workoutRange = workoutRange(date, startTime, endTime)
    return asSequence()
        .filter { it.category == "strength" && it.linkedWorkoutId == null }
        .mapNotNull { activity ->
            val activityStart = runCatching { Instant.parse(activity.startedAt) }.getOrNull() ?: return@mapNotNull null
            val activityEnd = runCatching { Instant.parse(activity.endedAt) }.getOrNull() ?: activityStart
            val score = workoutRange?.let { (workoutStart, workoutEnd) ->
                when {
                    activityEnd.isAfter(workoutStart) && activityStart.isBefore(workoutEnd) -> 0L
                    activityEnd.isBefore(workoutStart) -> Duration.between(activityEnd, workoutStart).absMinutes()
                    else -> Duration.between(workoutEnd, activityStart).absMinutes()
                }
            } ?: abs(Duration.between(activityStart, Instant.now()).toMinutes())
            if (score <= 120) activity to score else null
        }
        .sortedWith(compareBy<Pair<SavedActivitySession, Long>> { it.second }.thenByDescending { it.first.startedAt })
        .map { it.first }
        .take(3)
        .toList()
}

private fun workoutRange(date: String, startTime: String, endTime: String): Pair<Instant, Instant>? {
    return runCatching {
        val localDate = LocalDate.parse(date)
        val zone = ZoneId.systemDefault()
        val start = localDate.atTime(LocalTime.parse(startTime, DateTimeFormatter.ofPattern("HH:mm")))
            .atZone(zone).toInstant()
        val parsedEnd = LocalTime.parse(endTime, DateTimeFormatter.ofPattern("HH:mm"))
        val endTimeSafe = if (parsedEnd.isAfter(LocalTime.parse(startTime, DateTimeFormatter.ofPattern("HH:mm")))) {
            parsedEnd
        } else {
            LocalTime.parse(startTime, DateTimeFormatter.ofPattern("HH:mm")).plusMinutes(1)
        }
        val end = localDate.atTime(endTimeSafe).atZone(zone).toInstant()
        start to end
    }.getOrNull()
}

private fun Duration.absMinutes(): Long = abs(toMinutes())

private fun String.displayTime(): String = runCatching {
    Instant.parse(this)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm"))
}.getOrElse { this }

private fun Double?.clean(): String = when (this) {
    null -> "-"
    else -> if (this % 1.0 == 0.0) toInt().toString() else toString()
}
