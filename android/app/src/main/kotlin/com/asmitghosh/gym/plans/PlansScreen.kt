package com.asmitghosh.gym.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.asmitghosh.gym.AppViewModel
import com.asmitghosh.gym.data.ExerciseCatalog
import com.asmitghosh.gym.data.ExerciseOption
import com.asmitghosh.gym.data.RoutineExerciseInput
import com.asmitghosh.gym.data.RoutineSetTargetInput
import com.asmitghosh.gym.data.WorkoutRoutine
import com.asmitghosh.gym.data.WorkoutRoutineInput
import com.asmitghosh.gym.ui.ScreenHeader
import com.asmitghosh.gym.ui.SectionLabel

@Composable
fun PlansScreen(
    viewModel: AppViewModel,
    onStartRoutine: (WorkoutRoutine) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    var name by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var exercises by remember { mutableStateOf(emptyList<ExerciseDraft>()) }
    var showExercisePicker by remember { mutableStateOf(false) }
    val activeProgramId = state.snapshot.programs.firstOrNull { it.isActive }?.id

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader(
            title = "Plans",
            subtitle = "Reusable workout routines",
            modifier = Modifier.fillMaxWidth(),
        )

        state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.successMessage?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }

        if (state.snapshot.routines.isNotEmpty()) {
            SectionLabel("Saved routines")
            state.snapshot.routines.forEach { routine ->
                RoutineSummary(
                    routine = routine,
                    enabled = !state.isMutating,
                    onStart = { onStartRoutine(routine) },
                )
            }
        }

        SectionLabel("Create routine")
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            enabled = !state.isMutating,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Routine name") },
            singleLine = true,
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            enabled = !state.isMutating,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Notes") },
            minLines = 2,
        )

        exercises.forEachIndexed { index, exercise ->
            ExerciseEditor(
                index = index,
                draft = exercise,
                enabled = !state.isMutating,
                onChange = { updated ->
                    exercises = exercises.toMutableList().apply { this[index] = updated }
                },
                onRemove = {
                    exercises = exercises.toMutableList().apply { removeAt(index) }
                },
            )
        }

        OutlinedButton(
            onClick = { showExercisePicker = true },
            enabled = !state.isMutating,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("Add exercise", modifier = Modifier.padding(start = 8.dp))
        }

        Button(
            onClick = {
                viewModel.saveRoutine(
                    WorkoutRoutineInput(
                        name = name,
                        notes = notes,
                        programId = activeProgramId,
                        exercises = exercises.map { it.toInput() },
                    ),
                )
                name = ""
                notes = ""
                exercises = emptyList()
            },
            enabled = !state.isMutating && name.isNotBlank() && exercises.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (state.isMutating) "Saving" else "Save routine") }
        Spacer(Modifier.height(16.dp))
    }

    if (showExercisePicker) {
        ExercisePickerDialog(
            gymEquipment = state.snapshot.gymEquipment.toSet(),
            onSelect = { exercise ->
                exercises = exercises + ExerciseDraft(
                    exerciseKey = exercise.key,
                    exerciseName = exercise.name,
                    targets = listOf(SetTargetDraft(repsMin = "8", repsMax = "12", restSeconds = "90")),
                )
                showExercisePicker = false
            },
            onDismiss = { showExercisePicker = false },
        )
    }
}

@Composable
private fun RoutineSummary(
    routine: WorkoutRoutine,
    enabled: Boolean,
    onStart: () -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(routine.name, style = MaterialTheme.typography.titleMedium)
            routine.notes?.takeIf(String::isNotBlank)?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "${routine.exercises.size} exercises | ${routine.exercises.sumOf { it.setTargets.size }} sets",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onStart,
                enabled = enabled && routine.exercises.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text("Start workout", modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

@Composable
private fun ExerciseEditor(
    index: Int,
    draft: ExerciseDraft,
    enabled: Boolean,
    onChange: (ExerciseDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Exercise ${index + 1}", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onRemove, enabled = enabled) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove exercise")
                }
            }
            OutlinedTextField(
                value = draft.exerciseName,
                onValueChange = { onChange(draft.copy(exerciseName = it)) },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Exercise") },
                singleLine = true,
            )
            OutlinedTextField(
                value = draft.notes,
                onValueChange = { onChange(draft.copy(notes = it)) },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Exercise notes") },
                minLines = 1,
            )
            draft.targets.forEachIndexed { setIndex, target ->
                SetTargetEditor(
                    index = setIndex,
                    target = target,
                    enabled = enabled,
                    canRemove = draft.targets.size > 1,
                    onChange = { updated ->
                        onChange(draft.copy(targets = draft.targets.toMutableList().apply {
                            this[setIndex] = updated
                        }))
                    },
                    onRemove = {
                        onChange(draft.copy(targets = draft.targets.toMutableList().apply {
                            removeAt(setIndex)
                        }))
                    },
                )
            }
            TextButton(
                onClick = {
                    val previous = draft.targets.lastOrNull() ?: SetTargetDraft()
                    onChange(draft.copy(targets = draft.targets + previous))
                },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Add set target") }
        }
    }
}

@Composable
private fun SetTargetEditor(
    index: Int,
    target: SetTargetDraft,
    enabled: Boolean,
    canRemove: Boolean,
    onChange: (SetTargetDraft) -> Unit,
    onRemove: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Set ${index + 1}", style = MaterialTheme.typography.titleSmall)
            if (canRemove) {
                TextButton(onClick = onRemove, enabled = enabled) { Text("Remove") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Weight", target.targetWeightKg, enabled, Modifier.weight(1f)) {
                onChange(target.copy(targetWeightKg = it))
            }
            NumberField("Min reps", target.repsMin, enabled, Modifier.weight(1f)) {
                onChange(target.copy(repsMin = it))
            }
            NumberField("Max reps", target.repsMax, enabled, Modifier.weight(1f)) {
                onChange(target.copy(repsMax = it))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("RPE", target.rpe, enabled, Modifier.weight(1f)) {
                onChange(target.copy(rpe = it))
            }
            NumberField("Rest sec", target.restSeconds, enabled, Modifier.weight(1f)) {
                onChange(target.copy(restSeconds = it))
            }
        }
    }
}

@Composable
private fun ExercisePickerDialog(
    gymEquipment: Set<String>,
    onSelect: (ExerciseOption) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val available = ExerciseCatalog.availableExercises(gymEquipment).filter { exercise ->
        query.isBlank() ||
            exercise.name.contains(query, ignoreCase = true) ||
            exercise.muscleGroup.contains(query, ignoreCase = true)
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.medium) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 620.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Choose exercise", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    available.forEach { exercise ->
                        TextButton(onClick = { onSelect(exercise) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(exercise.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "${exercise.muscleGroup} | ${exercise.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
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

private data class ExerciseDraft(
    val exerciseKey: String?,
    val exerciseName: String,
    val notes: String = "",
    val targets: List<SetTargetDraft>,
) {
    fun toInput() = RoutineExerciseInput(
        exerciseKey = exerciseKey,
        exerciseName = exerciseName,
        notes = notes,
        setTargets = targets.map(SetTargetDraft::toInput),
    )
}

private data class SetTargetDraft(
    val targetWeightKg: String = "",
    val repsMin: String = "",
    val repsMax: String = "",
    val rpe: String = "",
    val restSeconds: String = "",
) {
    fun toInput() = RoutineSetTargetInput(
        targetWeightKg = targetWeightKg.toDoubleOrNull(),
        repsMin = repsMin.toIntOrNull(),
        repsMax = repsMax.toIntOrNull(),
        rpe = rpe.toDoubleOrNull(),
        restSeconds = restSeconds.toIntOrNull(),
    )
}
