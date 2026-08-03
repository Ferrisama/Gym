package com.asmitghosh.gym.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.asmitghosh.gym.health.sourceDisplayName
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.asmitghosh.gym.AppViewModel
import com.asmitghosh.gym.data.SavedActivitySession
import com.asmitghosh.gym.data.TimelineEntry
import com.asmitghosh.gym.ui.ScreenHeader
import com.asmitghosh.gym.ui.SectionLabel
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private enum class CalendarMetric(val label: String) {
    CALORIES_BURNED("Calories burnt"),
    CALORIES_CONSUMED("Calories consumed"),
}

@Composable
fun TimelineScreen(
    viewModel: AppViewModel,
    onOpenWorkout: (TimelineEntry.Workout) -> Unit,
    onEdit: (TimelineEntry) -> Unit,
    onEnrich: (SavedActivitySession) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsState()
    val entries = state.snapshot.timeline()
    var pendingDelete by remember { mutableStateOf<TimelineEntry?>(null) }
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }
    var calendarMetric by remember { mutableStateOf(CalendarMetric.CALORIES_BURNED) }

    val activityEntries = state.snapshot.activitySessions.map(TimelineEntry::HealthActivity)
    val visibleEntries = selectedDate?.let { selected ->
        entries.filter { it.date == selected.toString() }
    } ?: entries
    val dayGroups = visibleEntries.groupBy { it.date }.toSortedMap(reverseOrder())

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ScreenHeader(
            title = "History",
            subtitle = "Daily activity and logs",
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
            trailing = {
                IconButton(onClick = viewModel::refresh, enabled = !state.isLoading) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
            },
        )

        state.errorMessage?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
        }

        when {
            state.isLoading && entries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                item {
                    ActivityCalendar(
                        month = displayedMonth,
                        metric = calendarMetric,
                        entries = entries,
                        workoutDates = entries.filterIsInstance<TimelineEntry.Workout>()
                            .map { LocalDate.parse(it.date) }.toSet(),
                        selectedDate = selectedDate,
                        onPreviousMonth = { displayedMonth = displayedMonth.minusMonths(1) },
                        onNextMonth = { displayedMonth = displayedMonth.plusMonths(1) },
                        onMetricChange = { calendarMetric = it },
                        onDateSelected = { selectedDate = if (selectedDate == it) null else it },
                    )
                }

                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionLabel(
                            selectedDate?.format(DateTimeFormatter.ofPattern("d MMMM yyyy")) ?: "Recent days",
                            modifier = Modifier.weight(1f),
                        )
                        if (selectedDate != null) {
                            TextButton(onClick = { selectedDate = null }) { Text("Show all") }
                        }
                    }
                }

                if (dayGroups.isEmpty()) {
                    item {
                        Text(
                            "No entries for this day",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(dayGroups.entries.toList(), key = { it.key }) { (date, dayEntries) ->
                        DaySection(
                            date = LocalDate.parse(date),
                            entries = dayEntries,
                            enabled = !state.isMutating,
                            onOpenWorkout = onOpenWorkout,
                            onEdit = onEdit,
                            onDelete = { pendingDelete = it },
                            onEnrich = onEnrich,
                            onUnlink = viewModel::unlinkWorkoutActivity,
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        val logType = entry.logType ?: return@let
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete entry?") },
            text = { Text("This permanently removes the entry and its details.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteLog(entry.id, logType)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ActivityCalendar(
    month: YearMonth,
    metric: CalendarMetric,
    entries: List<TimelineEntry>,
    workoutDates: Set<LocalDate>,
    selectedDate: LocalDate?,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onMetricChange: (CalendarMetric) -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    val values = entries.groupBy { LocalDate.parse(it.date) }.mapValues { (_, dayEntries) ->
        when (metric) {
            CalendarMetric.CALORIES_BURNED -> dayEntries.sumOf(TimelineEntry::burnedCalories)
            CalendarMetric.CALORIES_CONSUMED -> dayEntries.sumOf(TimelineEntry::consumedCalories)
        }
    }
    val monthValues = values.filterKeys { YearMonth.from(it) == month }
    val maximum = monthValues.values.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPreviousMonth) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Previous month")
            }
            Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onNextMonth, enabled = month < YearMonth.now()) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Next month")
            }
        }
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            CalendarMetric.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = metric == option,
                    onClick = { onMetricChange(option) },
                    shape = SegmentedButtonDefaults.itemShape(index, CalendarMetric.entries.size),
                    label = { Text(option.label) },
                )
            }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                Text(
                    it,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val firstOffset = month.atDay(1).dayOfWeek.value - 1
        val cells = firstOffset + month.lengthOfMonth()
        repeat((cells + 6) / 7) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val dayNumber = week * 7 + weekday - firstOffset + 1
                    if (dayNumber !in 1..month.lengthOfMonth()) {
                        Box(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val date = month.atDay(dayNumber)
                        val value = values[date] ?: 0.0
                        CalendarDay(
                            date = date,
                            intensity = (value / maximum).toFloat().coerceIn(0f, 1f),
                            hasWorkoutDetails = date in workoutDates,
                            selected = selectedDate == date,
                            modifier = Modifier.weight(1f),
                            onClick = { onDateSelected(date) },
                        )
                    }
                }
            }
        }
        selectedDate?.let { date ->
            val dayValue = values[date] ?: 0.0
            Text(
                when (metric) {
                    CalendarMetric.CALORIES_BURNED -> "${dayValue.roundToInt()} kcal burnt"
                    CalendarMetric.CALORIES_CONSUMED -> "${dayValue.roundToInt()} kcal consumed"
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CalendarDay(
    date: LocalDate,
    intensity: Float,
    hasWorkoutDetails: Boolean,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val fill = if (intensity > 0f) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f + intensity * 0.64f)
    } else {
        Color.Transparent
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .padding(3.dp)
            .background(fill, CircleShape)
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                else Modifier,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium)
        if (hasWorkoutDetails) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                    .padding(2.dp),
            )
        }
    }
}

@Composable
private fun DaySection(
    date: LocalDate,
    entries: List<TimelineEntry>,
    enabled: Boolean,
    onOpenWorkout: (TimelineEntry.Workout) -> Unit,
    onEdit: (TimelineEntry) -> Unit,
    onDelete: (TimelineEntry) -> Unit,
    onEnrich: (SavedActivitySession) -> Unit,
    onUnlink: (String) -> Unit,
) {
    val activities = entries.mapNotNull { entry ->
        when (entry) {
            is TimelineEntry.HealthActivity -> entry.value
            is TimelineEntry.Workout -> entry.activity
            is TimelineEntry.Meal -> null
        }
    }
    val calories = activities.sumOf { it.caloriesKcal ?: 0.0 }.roundToInt()
    val consumed = entries.sumOf(TimelineEntry::consumedCalories).roundToInt()
    val minutes = activities.sumOf { it.durationMinutes }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column {
            Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), fontWeight = FontWeight.SemiBold)
            if (activities.isNotEmpty()) {
                Text(
                    "$calories kcal burnt | $consumed kcal consumed | $minutes training min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (consumed > 0) {
                Text(
                    "$consumed kcal consumed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        entries.forEach { entry ->
            TimelineItem(
                entry = entry,
                enabled = enabled,
                onOpen = { if (entry is TimelineEntry.Workout) onOpenWorkout(entry) },
                onEdit = { onEdit(entry) },
                onDelete = { onDelete(entry) },
                onEnrich = { onEnrich(it) },
                onUnlink = { onUnlink(entry.id) },
            )
        }
    }
}

private fun TimelineEntry.burnedCalories(): Double = when (this) {
    is TimelineEntry.HealthActivity -> value.caloriesKcal ?: 0.0
    is TimelineEntry.Workout -> activity?.caloriesKcal ?: 0.0
    is TimelineEntry.Meal -> 0.0
}

private fun TimelineEntry.consumedCalories(): Double = when (this) {
    is TimelineEntry.Meal -> value.items.sumOf { it.caloriesKcal ?: 0.0 }
    is TimelineEntry.HealthActivity,
    is TimelineEntry.Workout,
    -> 0.0
}

@Composable
private fun TimelineItem(
    entry: TimelineEntry,
    enabled: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onEnrich: (SavedActivitySession) -> Unit,
    onUnlink: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (entry is TimelineEntry.Workout) Modifier.clickable(onClick = onOpen) else Modifier,
            ),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(entry.title, style = MaterialTheme.typography.titleMedium)
                    Text(entry.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (entry.logType != null) {
                    IconButton(onClick = onEdit, enabled = enabled) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit entry")
                    }
                    IconButton(onClick = onDelete, enabled = enabled) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete entry")
                    }
                }
            }
            val activity = when (entry) {
                is TimelineEntry.HealthActivity -> entry.value
                is TimelineEntry.Workout -> entry.activity
                is TimelineEntry.Meal -> null
            }
            activity?.let {
                val sources = it.sourcePackages.ifEmpty {
                    listOfNotNull(it.primarySource)
                }.map(String::sourceDisplayName)
                Text(
                    sources.ifEmpty { listOf("Health Connect") }.joinToString(" + "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (entry is TimelineEntry.HealthActivity && entry.value.category == "strength") {
                TextButton(
                    onClick = { onEnrich(entry.value) },
                    enabled = enabled,
                ) { Text("Add workout details") }
            }
            if (entry is TimelineEntry.Workout && entry.activity != null) {
                TextButton(onClick = onUnlink, enabled = enabled) { Text("Unlink sensor session") }
            }
            if (entry.rawText.isNotBlank()) Text(entry.rawText, style = MaterialTheme.typography.bodySmall)
        }
    }
}
