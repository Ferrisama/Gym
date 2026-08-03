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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.asmitghosh.gym.ui.ScreenHeader
import java.time.LocalDate
import java.util.Locale
import kotlin.math.log10
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private val sections = listOf("Profile", "Gym", "Program", "Labs")

@Composable
fun ProfileScreen(
    viewModel: AppViewModel,
    profileCatalog: ProfileCatalog,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    var section by remember { mutableIntStateOf(0) }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader(
            title = "Profile",
            subtitle = "Context for your plan and coaching",
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
        )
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
            0 -> ProfileForm(viewModel, state.isMutating, profileCatalog)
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
private fun ProfileForm(
    viewModel: AppViewModel,
    isSaving: Boolean,
    profileCatalog: ProfileCatalog,
) {
    val state by viewModel.uiState.collectAsState()
    val profile = state.snapshot.profile
    var ethnicity by remember { mutableStateOf("") }
    var phenotype by remember { mutableStateOf("") }
    var dietaryPattern by remember { mutableStateOf("") }
    var sex by remember { mutableStateOf("") }
    var weightKg by remember { mutableStateOf("") }
    var heightCm by remember { mutableStateOf("") }
    var waistCm by remember { mutableStateOf("") }
    var neckCm by remember { mutableStateOf("") }
    var hipCm by remember { mutableStateOf("") }
    var selectedFamilyHistory by remember { mutableStateOf(emptySet<String>()) }
    var activeGoal by remember { mutableStateOf("") }
    val bmi = calculateBmi(weightKg.toDoubleOrNull(), heightCm.toDoubleOrNull())
    val bodyFatPercent = calculateBodyFatPercent(
        sex = sex,
        heightCm = heightCm.toDoubleOrNull(),
        waistCm = waistCm.toDoubleOrNull(),
        neckCm = neckCm.toDoubleOrNull(),
        hipCm = hipCm.toDoubleOrNull(),
    )
    val familyHistoryOptions = remember(ethnicity, profileCatalog) {
        profileCatalog.familyHistoryOptions(ethnicity)
    }

    LaunchedEffect(profile) {
        ethnicity = profile?.ethnicity.orEmpty()
        phenotype = profile?.bodyCompositionBaseline?.get("phenotype")?.jsonPrimitive?.contentOrNull.orEmpty()
        dietaryPattern = profile?.dietaryPattern.orEmpty()
        sex = profile?.bodyCompositionBaseline?.get("sex")?.jsonPrimitive?.contentOrNull.orEmpty()
        weightKg = profile?.bodyCompositionBaseline?.get("weightKg")?.jsonPrimitive?.contentOrNull.orEmpty()
        heightCm = profile?.bodyCompositionBaseline?.get("heightCm")?.jsonPrimitive?.contentOrNull.orEmpty()
        waistCm = profile?.bodyCompositionBaseline?.get("waistCm")?.jsonPrimitive?.contentOrNull.orEmpty()
        neckCm = profile?.bodyCompositionBaseline?.get("neckCm")?.jsonPrimitive?.contentOrNull.orEmpty()
        hipCm = profile?.bodyCompositionBaseline?.get("hipCm")?.jsonPrimitive?.contentOrNull.orEmpty()
        selectedFamilyHistory = profile?.familyHealthHistory.orEmpty()
            .split(";")
            .map(String::trim)
            .filter(String::isNotBlank)
            .toSet()
        activeGoal = profile?.activeGoal.orEmpty()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InfoText(
            "Profile details personalize defaults and help you track context. They are not medical advice or diagnosis.",
        )
        InfoDropdown(
            value = ethnicity,
            label = "Ethnicity",
            options = profileCatalog.ethnicities,
            info = profileCatalog.info("ethnicity"),
            enabled = !isSaving,
            onValueChange = { ethnicity = it },
        )
        InfoDropdown(
            value = phenotype,
            label = "Phenotype",
            options = profileCatalog.phenotypes,
            info = profileCatalog.info("phenotype"),
            enabled = !isSaving,
            onValueChange = { phenotype = it },
        )
        InfoDropdown(
            value = dietaryPattern,
            label = "Dietary pattern",
            options = profileCatalog.dietaryPatterns,
            info = profileCatalog.info("dietaryPattern"),
            enabled = !isSaving,
            onValueChange = { dietaryPattern = it },
        )
        InfoDropdown(
            value = sex,
            label = "Body-fat equation",
            options = profileCatalog.bodyFatEquations,
            info = profileCatalog.info("bodyFatEquation"),
            enabled = !isSaving,
            onValueChange = { sex = it },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoField(
                weightKg,
                { weightKg = it },
                "Weight kg",
                profileCatalog.info("weightKg"),
                Modifier.weight(1f),
                enabled = !isSaving,
            )
            InfoField(
                heightCm,
                { heightCm = it },
                "Height cm",
                profileCatalog.info("heightCm"),
                Modifier.weight(1f),
                enabled = !isSaving,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoField(
                waistCm,
                { waistCm = it },
                "Waist cm",
                profileCatalog.info("waistCm"),
                Modifier.weight(1f),
                enabled = !isSaving,
            )
            InfoField(
                neckCm,
                { neckCm = it },
                "Neck cm",
                profileCatalog.info("neckCm"),
                Modifier.weight(1f),
                enabled = !isSaving,
            )
        }
        InfoField(
            hipCm,
            { hipCm = it },
            "Hip cm",
            profileCatalog.info("hipCm"),
            enabled = !isSaving,
        )
        CalculatedMetric(
            title = "BMI",
            value = bmi?.let { it.clean() } ?: "Needs height and weight",
            info = profileCatalog.info("bmi"),
        )
        CalculatedMetric(
            title = "Estimated body fat",
            value = bodyFatPercent?.let { "${it.clean()}%" } ?: "Needs required measurements",
            info = profileCatalog.info("bodyFatPercent"),
        )
        MultiSelectField(
            label = "Family health history",
            selected = selectedFamilyHistory,
            options = familyHistoryOptions,
            info = profileCatalog.info("familyHistory"),
            enabled = !isSaving,
            onSelectedChange = { selectedFamilyHistory = it },
        )
        InfoField(
            activeGoal,
            { activeGoal = it },
            "Active goal",
            profileCatalog.info("activeGoal"),
            minLines = 2,
            enabled = !isSaving,
        )
        Button(
            onClick = {
                viewModel.saveProfile(ProfileInput(
                    ethnicity = ethnicity,
                    dietaryPattern = dietaryPattern,
                    bodyCompositionBaseline = buildJsonObject {
                        putInput("phenotype", phenotype)
                        putInput("sex", sex)
                        putInput("weightKg", weightKg)
                        putInput("heightCm", heightCm)
                        putInput("waistCm", waistCm)
                        putInput("neckCm", neckCm)
                        putInput("hipCm", hipCm)
                        bmi?.let { put("bmi", JsonPrimitive(it)) }
                        bodyFatPercent?.let { put("bodyFatPercent", JsonPrimitive(it)) }
                    },
                    familyHealthHistory = selectedFamilyHistory.sorted().joinToString("; "),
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
    modifier: Modifier = Modifier,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        minLines = minLines,
    )
}

@Composable
private fun InfoText(text: String) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
        Text(
            text,
            modifier = Modifier.padding(12.dp),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun InfoField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    info: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    enabled: Boolean = true,
) {
    var showInfo by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        minLines = minLines,
        trailingIcon = {
            IconButton(onClick = { showInfo = true }) {
                Icon(Icons.Default.Info, contentDescription = "About $label")
            }
        },
    )
    if (showInfo) InfoDialog(label, info, onDismiss = { showInfo = false })
}

@Composable
private fun InfoDropdown(
    value: String,
    label: String,
    options: List<String>,
    info: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
) {
    var showOptions by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { showOptions = true },
            enabled = enabled,
            modifier = Modifier.weight(1f).height(56.dp),
        ) {
            Text(value.ifBlank { label }, modifier = Modifier.weight(1f))
        }
        IconButton(onClick = { showInfo = true }) {
            Icon(Icons.Default.Info, contentDescription = "About $label")
        }
    }
    if (showOptions) {
        AlertDialog(
            onDismissRequest = { showOptions = false },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { option ->
                        TextButton(
                            onClick = {
                                onValueChange(option)
                                showOptions = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(option) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOptions = false }) { Text("Close") } },
        )
    }
    if (showInfo) InfoDialog(label, info, onDismiss = { showInfo = false })
}

@Composable
private fun MultiSelectField(
    label: String,
    selected: Set<String>,
    options: List<String>,
    info: String,
    enabled: Boolean,
    onSelectedChange: (Set<String>) -> Unit,
) {
    var showOptions by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { showOptions = true },
            enabled = enabled,
            modifier = Modifier.weight(1f).height(56.dp),
        ) {
            Text(
                if (selected.isEmpty()) label else selected.sorted().joinToString(", "),
                modifier = Modifier.weight(1f),
            )
        }
        IconButton(onClick = { showInfo = true }) {
            Icon(Icons.Default.Info, contentDescription = "About $label")
        }
    }
    if (showOptions) {
        AlertDialog(
            onDismissRequest = { showOptions = false },
            title = { Text(label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    options.forEach { option ->
                        Row(Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = option in selected,
                                onCheckedChange = { checked ->
                                    onSelectedChange(if (checked) selected + option else selected - option)
                                },
                            )
                            Text(option, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOptions = false }) { Text("Done") } },
            dismissButton = {
                TextButton(onClick = { onSelectedChange(emptySet()) }) { Text("Clear") }
            },
        )
    }
    if (showInfo) InfoDialog(label, info, onDismiss = { showInfo = false })
}

@Composable
private fun CalculatedMetric(title: String, value: String, info: String) {
    var showInfo by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(value, style = MaterialTheme.typography.titleMedium)
            }
            IconButton(onClick = { showInfo = true }) {
                Icon(Icons.Default.Info, contentDescription = "About $title")
            }
        }
    }
    if (showInfo) InfoDialog(title, info, onDismiss = { showInfo = false })
}

@Composable
private fun InfoDialog(title: String, text: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
    )
}

private fun kotlinx.serialization.json.JsonObjectBuilder.putInput(key: String, value: String) {
    if (value.isBlank()) return
    put(key, value.toDoubleOrNull()?.let(::JsonPrimitive) ?: JsonPrimitive(value))
}

internal fun calculateBmi(weightKg: Double?, heightCm: Double?): Double? {
    if (weightKg == null || heightCm == null || weightKg <= 0.0 || heightCm <= 0.0) return null
    val heightM = heightCm / 100.0
    return weightKg / (heightM * heightM)
}

internal fun calculateBodyFatPercent(
    sex: String,
    heightCm: Double?,
    waistCm: Double?,
    neckCm: Double?,
    hipCm: Double?,
): Double? {
    if (heightCm == null || waistCm == null || neckCm == null) return null
    if (heightCm <= 0.0 || waistCm <= 0.0 || neckCm <= 0.0) return null
    val heightIn = heightCm / 2.54
    val waistIn = waistCm / 2.54
    val neckIn = neckCm / 2.54
    return when (sex) {
        "Male" -> {
            val waistMinusNeck = waistIn - neckIn
            if (waistMinusNeck <= 0.0) null else {
                495.0 / (1.0324 - 0.19077 * log10(waistMinusNeck) + 0.15456 * log10(heightIn)) - 450.0
            }
        }
        "Female" -> {
            if (hipCm == null || hipCm <= 0.0) return null
            val hipIn = hipCm / 2.54
            val circumference = waistIn + hipIn - neckIn
            if (circumference <= 0.0) null else {
                495.0 / (1.29579 - 0.35004 * log10(circumference) + 0.22100 * log10(heightIn)) - 450.0
            }
        }
        else -> null
    }?.takeIf { it.isFinite() && it > 0.0 && it < 80.0 }
}

private fun Double.clean(): String = if (this % 1.0 == 0.0) toInt().toString() else String.format(Locale.US, "%.1f", this)
