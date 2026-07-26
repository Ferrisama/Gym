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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp

@Composable
fun LogEntryScreen(
    viewModel: LogEntryViewModel,
    onParsed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()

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
        Text(
            text = "Log entry",
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = "Workout or meal",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
