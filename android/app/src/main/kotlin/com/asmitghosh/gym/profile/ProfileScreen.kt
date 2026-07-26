package com.asmitghosh.gym.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.asmitghosh.gym.AppViewModel
import com.asmitghosh.gym.data.BiomarkerInput
import com.asmitghosh.gym.data.ExerciseCatalog
import com.asmitghosh.gym.data.ProfileInput
import com.asmitghosh.gym.data.ProgramInput
import java.time.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private val sections = listOf("Profile", "Gym", "Program", "Labs")

@Composable
fun ProfileScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsState()
    var section by remember { mutableIntStateOf(0) }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Profile", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 20.dp))
        Text("Context for your plan and coaching", color = MaterialTheme.colorScheme.onSurfaceVariant)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
            sections.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = section == index,
                    onClick = { section = index },
                    shape = SegmentedButtonDefaults.itemShape(index, sections.size),
                    label = { Text(label) },
                )
            }
        }
        state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        state.successMessage?.let { Text(it, color = MaterialTheme.colorScheme.tertiary) }
        when (section) {
            0 -> ProfileForm(viewModel, state.isMutating)
            1 -> GymEquipmentForm(viewModel, state.isMutating)
            2 -> ProgramForm(viewModel, state.isMutating)
            else -> BiomarkerForm(viewModel, state.isMutating)
        }
    }
}

@Composable
private fun GymEquipmentForm(viewModel: AppViewModel, isSaving: Boolean) {
    val state by viewModel.uiState.collectAsState()
    var selected by remember { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(state.snapshot.gymEquipment) {
        selected = state.snapshot.gymEquipment.toSet()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ExerciseCatalog.equipment.groupBy { it.group }.forEach { (group, equipment) ->
            Text(
                group,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            equipment.forEach { option ->
                Row(Modifier.fillMaxWidth()) {
                    Checkbox(
                        checked = option.key in selected,
                        onCheckedChange = { checked ->
                            selected = if (checked) selected + option.key else selected - option.key
                        },
                        enabled = !isSaving,
                    )
                    Text(option.name, modifier = Modifier.padding(top = 12.dp))
                }
            }
        }
        Button(
            onClick = { viewModel.saveGymEquipment(selected) },
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (isSaving) "Saving" else "Save gym equipment") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ProfileForm(viewModel: AppViewModel, isSaving: Boolean) {
    val state by viewModel.uiState.collectAsState()
    val profile = state.snapshot.profile
    var ethnicity by remember { mutableStateOf("") }
    var dietaryPattern by remember { mutableStateOf("") }
    var weightKg by remember { mutableStateOf("") }
    var heightCm by remember { mutableStateOf("") }
    var bodyFatPercent by remember { mutableStateOf("") }
    var familyHistory by remember { mutableStateOf("") }
    var activeGoal by remember { mutableStateOf("") }

    LaunchedEffect(profile) {
        ethnicity = profile?.ethnicity.orEmpty()
        dietaryPattern = profile?.dietaryPattern.orEmpty()
        weightKg = profile?.bodyCompositionBaseline?.get("weightKg")?.jsonPrimitive?.contentOrNull.orEmpty()
        heightCm = profile?.bodyCompositionBaseline?.get("heightCm")?.jsonPrimitive?.contentOrNull.orEmpty()
        bodyFatPercent = profile?.bodyCompositionBaseline?.get("bodyFatPercent")?.jsonPrimitive?.contentOrNull.orEmpty()
        familyHistory = profile?.familyHealthHistory.orEmpty()
        activeGoal = profile?.activeGoal.orEmpty()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Field(ethnicity, { ethnicity = it }, "Ethnicity / phenotype")
        Field(dietaryPattern, { dietaryPattern = it }, "Dietary pattern")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(weightKg, { weightKg = it }, "Weight kg", Modifier.weight(1f))
            Field(heightCm, { heightCm = it }, "Height cm", Modifier.weight(1f))
        }
        Field(bodyFatPercent, { bodyFatPercent = it }, "Body fat %")
        Field(familyHistory, { familyHistory = it }, "Family health history", minLines = 2)
        Field(activeGoal, { activeGoal = it }, "Active goal", minLines = 2)
        Button(
            onClick = {
                viewModel.saveProfile(ProfileInput(
                    ethnicity = ethnicity,
                    dietaryPattern = dietaryPattern,
                    bodyCompositionBaseline = buildJsonObject {
                        putInput("weightKg", weightKg)
                        putInput("heightCm", heightCm)
                        putInput("bodyFatPercent", bodyFatPercent)
                    },
                    familyHealthHistory = familyHistory,
                    activeGoal = activeGoal,
                ))
            },
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (isSaving) "Saving" else "Save profile") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ProgramForm(viewModel: AppViewModel, isSaving: Boolean) {
    val state by viewModel.uiState.collectAsState()
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var startsOn by remember { mutableStateOf(LocalDate.now().toString()) }
    var endsOn by remember { mutableStateOf("") }
    var active by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        state.snapshot.programs.forEach { program ->
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                Column(Modifier.padding(12.dp)) {
                    Text(program.name, style = MaterialTheme.typography.titleMedium)
                    Text(program.description)
                    Text(
                        "${program.startsOn} to ${program.endsOn ?: "ongoing"}${if (program.isActive) " | Active" else ""}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!program.isActive) {
                        TextButton(
                            onClick = { viewModel.setActiveProgram(program.id) },
                            enabled = !isSaving,
                        ) { Text("Make active") }
                    }
                }
            }
        }
        Text("Add program", style = MaterialTheme.typography.titleLarge)
        Field(name, { name = it }, "Name")
        Field(description, { description = it }, "Description", minLines = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(startsOn, { startsOn = it }, "Starts YYYY-MM-DD", Modifier.weight(1f))
            Field(endsOn, { endsOn = it }, "Ends (optional)", Modifier.weight(1f))
        }
        Row {
            Checkbox(checked = active, onCheckedChange = { active = it })
            Text("Set as active", modifier = Modifier.padding(top = 12.dp))
        }
        Button(
            onClick = {
                viewModel.saveProgram(ProgramInput(name, description, startsOn, endsOn.ifBlank { null }, active))
                name = ""
                description = ""
            },
            enabled = !isSaving && name.isNotBlank() && description.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (isSaving) "Saving" else "Add program") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun BiomarkerForm(viewModel: AppViewModel, isSaving: Boolean) {
    val state by viewModel.uiState.collectAsState()
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var markersText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        state.snapshot.biomarkers.forEach { record ->
            Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                Column(Modifier.padding(12.dp)) {
                    Text(record.recordedOn, style = MaterialTheme.typography.titleMedium)
                    Text(record.markers.entries.joinToString(" | ") { "${it.key}: ${it.value.jsonPrimitive.content}" })
                    record.notes?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        Text("Add lab record", style = MaterialTheme.typography.titleLarge)
        Field(date, { date = it }, "Recorded YYYY-MM-DD")
        Field(
            markersText,
            { markersText = it },
            "Markers, one per line (HbA1c=5.4)",
            minLines = 4,
        )
        Field(notes, { notes = it }, "Notes", minLines = 2)
        Button(
            onClick = {
                val markers = buildJsonObject {
                    markersText.lineSequence().forEach { line ->
                        val parts = line.split("=", limit = 2)
                        if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                            putInput(parts[0].trim(), parts[1].trim())
                        }
                    }
                }
                viewModel.saveBiomarker(BiomarkerInput(date, markers, notes))
                markersText = ""
                notes = ""
            },
            enabled = !isSaving && markersText.contains("="),
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(if (isSaving) "Saving" else "Add lab record") }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Field(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        minLines = minLines,
    )
}

private fun kotlinx.serialization.json.JsonObjectBuilder.putInput(key: String, value: String) {
    if (value.isBlank()) return
    put(key, value.toDoubleOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(value))
}
