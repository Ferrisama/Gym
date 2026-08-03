package com.asmitghosh.gym.parselog

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.asmitghosh.gym.data.ExerciseCatalog
import com.asmitghosh.gym.data.ExerciseOption

@Composable
fun ResultScreen(
    viewModel: LogEntryViewModel,
    gymEquipment: List<String>,
    onDiscarded: () -> Unit,
    onConfirmed: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.confirmed) {
        if (state.confirmed) onConfirmed()
    }
    val parseResult = state.parseResult ?: return
    BackHandler(enabled = !state.isSaving) {
        viewModel.onDiscardResult()
        onDiscarded()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 20.dp),
    ) {
        Text(
            text = if (state.editingId == null) "Review entry" else "Edit entry",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "Check the structured values before saving",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (parseResult) {
                is ParseResult.Workout -> {
                    item {
                        if (state.pendingActivitySessionId != null) {
                            Text(
                                "Adding details to a Health Connect strength session",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (state.pendingRoutineTemplateId != null) {
                            Text(
                                "Started from a saved routine",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state.startTime,
                                onValueChange = viewModel::onStartTimeChange,
                                enabled = !state.isSaving,
                                modifier = Modifier.weight(1f),
                                label = { Text("Start") },
                                placeholder = { Text("HH:mm") },
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = state.endTime,
                                onValueChange = viewModel::onEndTimeChange,
                                enabled = !state.isSaving,
                                modifier = Modifier.weight(1f),
                                label = { Text("End") },
                                placeholder = { Text("HH:mm") },
                                singleLine = true,
                            )
                        }
                    }
                    item {
                        OutlinedTextField(
                            value = parseResult.notes.orEmpty(),
                            onValueChange = viewModel::updateWorkoutNotes,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Notes") },
                        )
                    }
                    itemsIndexed(parseResult.sets) { index, set ->
                        WorkoutSetEditor(
                            index = index,
                            set = set,
                            enabled = !state.isSaving,
                            canRemove = parseResult.sets.size > 1,
                            gymEquipment = gymEquipment.toSet(),
                            onChange = { viewModel.updateWorkoutSet(index, it) },
                            onDuplicate = { viewModel.duplicateWorkoutSet(index) },
                            onRemove = { viewModel.removeWorkoutSet(index) },
                        )
                    }
                    item {
                        OutlinedButton(
                            onClick = viewModel::addWorkoutSet,
                            enabled = !state.isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Add set") }
                    }
                }
                is ParseResult.Meal -> {
                    item {
                        OutlinedTextField(
                            value = parseResult.mealType.orEmpty(),
                            onValueChange = viewModel::updateMealType,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Meal type") },
                        )
                    }
                    itemsIndexed(parseResult.items) { index, item ->
                        MealItemEditor(
                            index = index,
                            item = item,
                            enabled = !state.isSaving,
                            canRemove = parseResult.items.size > 1,
                            onChange = { viewModel.updateMealItem(index, it) },
                            onRemove = { viewModel.removeMealItem(index) },
                        )
                    }
                    item {
                        OutlinedButton(
                            onClick = viewModel::addMealItem,
                            enabled = !state.isSaving,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Add food") }
                    }
                }
            }
        }

        state.saveErrorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = {
                    viewModel.onDiscardResult()
                    onDiscarded()
                },
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f).height(52.dp),
            ) { Text("Cancel") }
            Button(
                onClick = viewModel::onConfirmResult,
                enabled = !state.isSaving,
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.size(8.dp))
                }
                Text(if (state.isSaving) "Saving" else "Save")
            }
        }
    }
}

@Composable
private fun WorkoutSetEditor(
    index: Int,
    set: ParsedSet,
    enabled: Boolean,
    canRemove: Boolean,
    gymEquipment: Set<String>,
    onChange: (ParsedSet) -> Unit,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
) {
    var showExercisePicker by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Set ${index + 1}", style = MaterialTheme.typography.titleSmall)
                Row {
                    androidx.compose.material3.IconButton(onClick = onDuplicate, enabled = enabled) {
                        androidx.compose.material3.Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Duplicate set",
                        )
                    }
                    if (canRemove) TextButton(onClick = onRemove, enabled = enabled) { Text("Remove") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = set.exerciseName,
                    onValueChange = { onChange(set.copy(exerciseName = it, confidence = Confidence.CONFIDENT)) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    label = { Text("Exercise") },
                    singleLine = true,
                )
                androidx.compose.material3.IconButton(
                    onClick = { showExercisePicker = true },
                    enabled = enabled,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    androidx.compose.material3.Icon(Icons.Default.Search, contentDescription = "Choose exercise")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Weight kg", set.weightKg, enabled, Modifier.weight(1f)) {
                    onChange(set.copy(weightKg = it, confidence = Confidence.CONFIDENT))
                }
                IntegerField("Reps", set.reps, enabled, Modifier.weight(1f)) {
                    onChange(set.copy(reps = it, confidence = Confidence.CONFIDENT))
                }
                NumberField("RPE", set.rpe, enabled, Modifier.weight(1f)) {
                    onChange(set.copy(rpe = it, confidence = Confidence.CONFIDENT))
                }
            }
        }
    }
    if (showExercisePicker) {
        ExercisePickerDialog(
            gymEquipment = gymEquipment,
            onSelect = {
                onChange(set.copy(exerciseName = it.name, confidence = Confidence.CONFIDENT))
                showExercisePicker = false
            },
            onDismiss = { showExercisePicker = false },
        )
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
        query.isBlank() || exercise.name.contains(query, ignoreCase = true) ||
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
                    singleLine = true,
                )
                if (gymEquipment.isEmpty()) {
                    Text(
                        "Showing the full catalogue until gym equipment is configured",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(Modifier.weight(1f)) {
                    items(available, key = { it.key }) { exercise ->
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
private fun MealItemEditor(
    index: Int,
    item: ParsedMealItem,
    enabled: Boolean,
    canRemove: Boolean,
    onChange: (ParsedMealItem) -> Unit,
    onRemove: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Food ${index + 1}", style = MaterialTheme.typography.titleSmall)
                if (canRemove) TextButton(onClick = onRemove, enabled = enabled) { Text("Remove") }
            }
            OutlinedTextField(
                value = item.foodName,
                onValueChange = { onChange(item.copy(foodName = it, confidence = Confidence.CONFIDENT)) },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Food") },
                singleLine = true,
            )
            OutlinedTextField(
                value = item.quantityDescription,
                onValueChange = { onChange(item.copy(quantityDescription = it, confidence = Confidence.CONFIDENT)) },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Quantity") },
                singleLine = true,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("kcal", item.caloriesKcal, enabled, Modifier.weight(1f)) {
                    onChange(item.copy(caloriesKcal = it, confidence = Confidence.CONFIDENT))
                }
                NumberField("Protein", item.proteinG, enabled, Modifier.weight(1f)) {
                    onChange(item.copy(proteinG = it, confidence = Confidence.CONFIDENT))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Carbs", item.carbsG, enabled, Modifier.weight(1f)) {
                    onChange(item.copy(carbsG = it, confidence = Confidence.CONFIDENT))
                }
                NumberField("Fat", item.fatG, enabled, Modifier.weight(1f)) {
                    onChange(item.copy(fatG = it, confidence = Confidence.CONFIDENT))
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    label: String,
    value: Double?,
    enabled: Boolean,
    modifier: Modifier,
    onChange: (Double?) -> Unit,
) {
    OutlinedTextField(
        value = value?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }.orEmpty(),
        onValueChange = { onChange(it.toDoubleOrNull()) },
        enabled = enabled,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
private fun IntegerField(
    label: String,
    value: Int?,
    enabled: Boolean,
    modifier: Modifier,
    onChange: (Int?) -> Unit,
) {
    OutlinedTextField(
        value = value?.toString().orEmpty(),
        onValueChange = { onChange(it.toIntOrNull()) },
        enabled = enabled,
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}
