package com.asmitghosh.gym.parselog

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.asmitghosh.gym.data.FoodOption
import com.asmitghosh.gym.ui.ScreenHeader

@Composable
fun LogEntryScreen(
    viewModel: LogEntryViewModel,
    onParsed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    var mealMode by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.parseResult) {
        if (state.parseResult != null) onParsed()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
        ScreenHeader(
            title = "Log entry",
            subtitle = "Workout or meal",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(24.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            LogType.entries.forEachIndexed { index, logType ->
                SegmentedButton(
                    selected = state.logType == logType,
                    onClick = { viewModel.onLogTypeChange(logType) },
                    enabled = !state.isLoading,
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = LogType.entries.size,
                    ),
                    label = {
                        Text(if (logType == LogType.WORKOUT) "Workout" else "Meal")
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = state.date,
            onValueChange = viewModel::onDateChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading,
            singleLine = true,
            label = { Text("Date") },
            placeholder = { Text("YYYY-MM-DD") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (state.logType == LogType.WORKOUT) {
            OutlinedButton(
                onClick = viewModel::onStructuredWorkout,
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) { Text("Build structured workout") }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Or describe the workout",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (state.logType == LogType.MEAL) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Quick", "Text").forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = mealMode == index,
                        onClick = { mealMode = index },
                        enabled = !state.isLoading,
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        label = { Text(label) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (mealMode == 0) {
                QuickMealBuilder(
                    enabled = !state.isLoading,
                    selectedItems = state.quickMealItems,
                    foods = state.foodSearchResults,
                    isSearching = state.isFoodSearchLoading,
                    searchMessage = state.foodSearchMessage,
                    onSearch = viewModel::searchFoodOptions,
                    onAddFood = viewModel::addQuickFood,
                    onRemoveFood = viewModel::removeQuickFood,
                    onReview = viewModel::reviewQuickMeal,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    "Or describe the meal",
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        OutlinedTextField(
            value = state.rawText,
            onValueChange = viewModel::onRawTextChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading,
            minLines = 6,
            maxLines = 10,
            label = {
                Text(
                    if (state.logType == LogType.WORKOUT) "Workout details" else "Meal details",
                )
            },
            placeholder = {
                Text(
                    if (state.logType == LogType.WORKOUT) {
                        "Bench press 4x8 at 70 kg, RPE 8"
                    } else {
                        "One bowl of dal, rice and two rotis"
                    },
                )
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )

        state.errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = viewModel::onManualEntry) {
                Text("Enter manually")
            }
        }

        if (state.confirmed) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Entry confirmed",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = viewModel::onParseClicked,
            enabled = !state.isLoading && state.rawText.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Text(
                    when {
                        state.isLoading -> "Parsing"
                        state.errorMessage != null -> "Retry"
                        else -> "Review entry"
                    },
                )
            }
        }
    }
}

@Composable
private fun QuickMealBuilder(
    enabled: Boolean,
    selectedItems: List<ParsedMealItem>,
    foods: List<FoodOption>,
    isSearching: Boolean,
    searchMessage: String?,
    onSearch: (String) -> Unit,
    onAddFood: (FoodOption, Double) -> Unit,
    onRemoveFood: (Int) -> Unit,
    onReview: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var servings by remember { mutableStateOf("1") }
    LaunchedEffect(query) {
        onSearch(query)
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Quick meal", style = MaterialTheme.typography.titleMedium)
            if (selectedItems.isNotEmpty()) {
                Text(
                    "${selectedItems.size} item${if (selectedItems.size == 1) "" else "s"} selected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                selectedItems.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.foodName.ifBlank { "Food" })
                            Text(
                                item.quantityDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onRemoveFood(index) }, enabled = enabled) {
                            Text("Remove")
                        }
                    }
                }
                Button(
                    onClick = onReview,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Review quick meal")
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Search food or product") },
                singleLine = true,
            )
            OutlinedTextField(
                value = servings,
                onValueChange = { servings = it },
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Servings") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            foods.forEach { food ->
                OutlinedButton(
                    onClick = {
                        onAddFood(food, servings.toDoubleOrNull() ?: 1.0)
                    },
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(food.name)
                        Text(
                            "${food.defaultUnit} | ${food.caloriesKcal.toInt()} kcal | P ${food.proteinG.clean()} g",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (food.source != "offline_seed") {
                            Text(
                                food.source.replace('_', ' '),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            if (isSearching) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Searching USDA and Indian food data", style = MaterialTheme.typography.bodySmall)
                }
            }
            searchMessage?.let {
                Text(
                    "Food database unavailable; showing offline foods",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun Double.clean(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()
