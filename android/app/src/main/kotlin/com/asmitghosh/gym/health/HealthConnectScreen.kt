package com.asmitghosh.gym.health

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HealthConnectScreen(
    viewModel: HealthConnectViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = HealthConnectPermissions.contract(),
        onResult = viewModel::onPermissionsResult,
    )

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column {
                    Text("Health data", style = MaterialTheme.typography.headlineSmall)
                    Text("Last 7 days", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (state.hasAllPermissions) {
                IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh health data")
                }
            }
        }

        when (state.availability) {
            null -> CircularProgressIndicator()
            HealthAvailability.UNAVAILABLE -> StatusBand(
                "Health Connect unavailable",
                "This device cannot provide Health Connect records.",
            )
            HealthAvailability.UPDATE_REQUIRED -> StatusBand(
                "Health Connect update required",
                "Update the Health Connect system component before continuing.",
            )
            HealthAvailability.AVAILABLE -> {
                if (!state.hasAllPermissions) {
                    StatusBand(
                        "Access required",
                        "Choose which activity records Gym may read from Health Connect.",
                    )
                    Button(
                        onClick = { permissionLauncher.launch(HealthConnectPermissions.required) },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) { Text("Review access") }
                } else if (state.isLoading) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator()
                        Text("Reading Health Connect", modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        }

        state.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            OutlinedButton(onClick = viewModel::refresh, modifier = Modifier.fillMaxWidth()) {
                Text("Retry")
            }
        }

        state.summary?.let { summary ->
            Text("Today", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric("Steps", summary.todaySteps.toString(), Modifier.weight(1f))
                Metric("Distance", "${summary.todayDistanceKm.oneDecimal()} km", Modifier.weight(1f))
            }
            Metric(
                "Total calories",
                "${summary.todayTotalCaloriesKcal.roundToInt()} kcal",
                Modifier.fillMaxWidth(),
            )
            DiagnosticBand(
                "Sources",
                summary.sourcePackages.takeIf { it.isNotEmpty() }
                    ?.joinToString { it.displayName() }
                    ?: "No source records",
            )
            Button(
                onClick = viewModel::importHistory,
                enabled = !state.isImporting,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (state.isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(22.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Import previous 30 days")
                }
            }
            state.importMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.primary)
            }

            Text("Activity", style = MaterialTheme.typography.titleLarge)
            DiagnosticBand(
                "Exercise sessions",
                "${summary.exerciseCount} sessions | ${summary.exerciseMinutes} min",
            )
            DiagnosticBand(
                "Heart rate",
                summary.averageHeartRateBpm?.let {
                    "Average $it bpm | Max ${summary.maximumHeartRateBpm} bpm"
                } ?: "No samples",
            )
            DiagnosticBand(
                "Average speed",
                summary.averageSpeedKph?.let { "${it.oneDecimal()} km/h" } ?: "No samples",
            )
            DiagnosticBand("Sleep", "${summary.sleepHours.oneDecimal()} hours")

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatusBand(title: String, detail: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun DiagnosticBand(label: String, value: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Column(Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun Double.oneDecimal(): String = String.format(Locale.US, "%.1f", this)

private fun String.displayName(): String = when (this) {
    "com.nothing.smartcenter" -> "Nothing X"
    "com.google.android.apps.fitness" -> "Fit"
    "com.google.android.gms" -> "Google Play services"
    else -> substringAfterLast('.').replaceFirstChar(Char::uppercase)
}
