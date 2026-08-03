package com.asmitghosh.gym.parselog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asmitghosh.gym.data.GymResult
import com.asmitghosh.gym.data.EnrichedWorkoutInput
import com.asmitghosh.gym.data.FoodCatalog
import com.asmitghosh.gym.data.FoodOption
import com.asmitghosh.gym.data.FoodSearchService
import com.asmitghosh.gym.data.SavedActivitySession
import com.asmitghosh.gym.data.SavedWorkout
import com.asmitghosh.gym.data.TimelineEntry
import com.asmitghosh.gym.data.UpdateLogInput
import com.asmitghosh.gym.data.WorkoutRoutine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class LogEntryViewModel(
    private val parseLogService: ParseLogService,
    private val parsedLogRepository: ParsedLogRepository,
    private val updateLog: suspend (UpdateLogInput) -> GymResult<Unit> = {
        GymResult.Failure("Editing is unavailable")
    },
    private val saveEnrichedWorkout: suspend (EnrichedWorkoutInput) -> GymResult<String> = {
        GymResult.Failure("Workout timing is unavailable")
    },
    private val foodSearchService: FoodSearchService? = null,
    private val initialDate: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LogEntryUiState(date = initialDate))
    val uiState: StateFlow<LogEntryUiState> = _uiState.asStateFlow()

    private var parseJob: Job? = null
    private var saveJob: Job? = null
    private var foodSearchJob: Job? = null

    fun onLogTypeChange(logType: LogType) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        _uiState.update {
            it.copy(
                logType = logType,
                quickMealItems = if (logType == LogType.MEAL) it.quickMealItems else emptyList(),
                errorMessage = null,
                confirmed = false,
            )
        }
    }

    fun onDateChange(date: String) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        _uiState.update { it.copy(date = date, errorMessage = null) }
    }

    fun onRawTextChange(rawText: String) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        _uiState.update {
            it.copy(rawText = rawText, errorMessage = null, confirmed = false)
        }
    }

    fun onParseClicked() {
        val currentState = _uiState.value
        if (currentState.isLoading || currentState.isSaving || parseJob?.isActive == true) return
        if (currentState.rawText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter a workout or meal first") }
            return
        }
        if (currentState.date.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter a date") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null, confirmed = false) }
        parseJob = viewModelScope.launch {
            val request = ParseLogRequest(
                logType = currentState.logType,
                rawText = currentState.rawText,
                date = currentState.date,
            )
            when (val result = parseLogService.parse(request)) {
                is ParseLogResult.Success -> _uiState.update {
                    it.copy(isLoading = false, parseResult = result.result)
                }

                is ParseLogResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    fun onDiscardResult() {
        if (_uiState.value.isSaving) return
        _uiState.update {
            it.copy(
                parseResult = null,
                quickMealItems = emptyList(),
                editingId = null,
                saveErrorMessage = null,
                pendingRoutineTemplateId = null,
            )
        }
    }

    fun onManualEntry() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        val result = when (state.logType) {
            LogType.WORKOUT -> ParseResult.Workout(
                sets = listOf(ParsedSet("", null, null, null, Confidence.UNCERTAIN)),
                notes = null,
            )
            LogType.MEAL -> ParseResult.Meal(
                mealType = null,
                items = listOf(ParsedMealItem("", "", null, null, null, null, Confidence.UNCERTAIN)),
            )
        }
        _uiState.update { it.copy(parseResult = result, errorMessage = null, confirmed = false) }
    }

    fun reviewQuickMeal() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        if (state.quickMealItems.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Add at least one food") }
            return
        }
        _uiState.update {
            it.copy(
                logType = LogType.MEAL,
                rawText = "Quick meal",
                parseResult = ParseResult.Meal(
                    mealType = "meal",
                    items = state.quickMealItems,
                ),
                errorMessage = null,
                confirmed = false,
            )
        }
    }

    fun addQuickFood(food: FoodOption, servings: Double = 1.0) {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        val item = food.toParsedMealItem(servings)
        _uiState.update {
            it.copy(
                logType = LogType.MEAL,
                rawText = "Quick meal",
                quickMealItems = state.quickMealItems + item,
                parseResult = null,
                errorMessage = null,
                confirmed = false,
            )
        }
    }

    fun searchFoodOptions(query: String) {
        foodSearchJob?.cancel()
        val localFallback = FoodCatalog.search(query).take(12)
        val service = foodSearchService
        if (service == null || query.isBlank()) {
            _uiState.update {
                it.copy(
                    foodSearchResults = localFallback,
                    isFoodSearchLoading = false,
                    foodSearchMessage = null,
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                foodSearchResults = localFallback,
                isFoodSearchLoading = true,
                foodSearchMessage = null,
            )
        }
        foodSearchJob = viewModelScope.launch {
            try {
                val remote = service.search(query, 12)
                _uiState.update {
                    it.copy(
                        foodSearchResults = remote.ifEmpty { localFallback },
                        isFoodSearchLoading = false,
                        foodSearchMessage = null,
                    )
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        foodSearchResults = localFallback,
                        isFoodSearchLoading = false,
                        foodSearchMessage = exception.message ?: "Using offline foods",
                    )
                }
            }
        }
    }

    fun removeQuickFood(index: Int) {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        _uiState.update {
            it.copy(
                quickMealItems = state.quickMealItems.filterIndexed { itemIndex, _ -> itemIndex != index },
                errorMessage = null,
            )
        }
    }

    fun onStructuredWorkout() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
        val now = java.time.ZonedDateTime.now()
        _uiState.update {
            it.copy(
                logType = LogType.WORKOUT,
                rawText = "Structured workout",
                parseResult = ParseResult.Workout(
                    sets = listOf(ParsedSet("", null, null, null, Confidence.CONFIDENT)),
                    notes = null,
                ),
                errorMessage = null,
                confirmed = false,
                startTime = now.minusHours(1).format(timeFormatter),
                endTime = now.format(timeFormatter),
                pendingActivitySessionId = null,
                pendingRoutineTemplateId = null,
            )
        }
    }

    fun enrichActivity(activity: SavedActivitySession) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        val zone = ZoneId.systemDefault()
        val start = Instant.parse(activity.startedAt).atZone(zone)
        val end = Instant.parse(activity.endedAt).atZone(zone)
        _uiState.value = LogEntryUiState(
            logType = LogType.WORKOUT,
            date = start.toLocalDate().toString(),
            rawText = "Details for ${activity.activityType}",
            parseResult = ParseResult.Workout(
                sets = listOf(ParsedSet("", null, null, null, Confidence.CONFIDENT)),
                notes = null,
            ),
            startTime = start.format(timeFormatter),
            endTime = end.format(timeFormatter),
            pendingActivitySessionId = activity.id,
        )
    }

    fun startRoutine(routine: WorkoutRoutine) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        val now = java.time.ZonedDateTime.now()
        val sets = routine.exercises.flatMap { exercise ->
            exercise.setTargets.map { target ->
                ParsedSet(
                    exerciseName = exercise.exerciseName,
                    weightKg = target.targetWeightKg,
                    reps = target.repsMax ?: target.repsMin,
                    rpe = target.rpe,
                    confidence = Confidence.CONFIDENT,
                )
            }
        }
        _uiState.value = LogEntryUiState(
            logType = LogType.WORKOUT,
            date = now.toLocalDate().toString(),
            rawText = "Routine: ${routine.name}",
            parseResult = ParseResult.Workout(
                sets = sets.ifEmpty {
                    listOf(ParsedSet("", null, null, null, Confidence.CONFIDENT))
                },
                notes = routine.notes?.takeIf(String::isNotBlank)?.let { "From ${routine.name}: $it" }
                    ?: "From ${routine.name}",
            ),
            startTime = now.format(timeFormatter),
            endTime = now.format(timeFormatter),
            pendingRoutineTemplateId = routine.id,
        )
    }

    fun repeatWorkout(workout: SavedWorkout) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        val now = java.time.ZonedDateTime.now()
        _uiState.value = LogEntryUiState(
            logType = LogType.WORKOUT,
            date = now.toLocalDate().toString(),
            rawText = "Repeat: ${workout.sets.firstOrNull()?.exerciseName ?: "Workout"}",
            parseResult = ParseResult.Workout(
                sets = workout.sets.map {
                    ParsedSet(
                        exerciseName = it.exerciseName,
                        weightKg = it.weightKg,
                        reps = it.reps,
                        rpe = it.rpe,
                        confidence = Confidence.CONFIDENT,
                    )
                }.ifEmpty {
                    listOf(ParsedSet("", null, null, null, Confidence.CONFIDENT))
                },
                notes = workout.notes,
            ),
            startTime = now.format(timeFormatter),
            endTime = now.format(timeFormatter),
            pendingRoutineTemplateId = workout.routineTemplateId,
        )
    }

    fun onStartTimeChange(value: String) {
        if (!_uiState.value.isSaving) _uiState.update { it.copy(startTime = value, saveErrorMessage = null) }
    }

    fun onEndTimeChange(value: String) {
        if (!_uiState.value.isSaving) _uiState.update { it.copy(endTime = value, saveErrorMessage = null) }
    }

    fun onActivitySessionSelected(activitySessionId: String?) {
        if (!_uiState.value.isSaving) {
            _uiState.update { it.copy(pendingActivitySessionId = activitySessionId, saveErrorMessage = null) }
        }
    }

    fun editSavedEntry(entry: TimelineEntry) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        val logType = entry.logType ?: return
        val parseResult = entry.parseResult ?: return
        _uiState.value = LogEntryUiState(
            logType = logType,
            date = entry.date,
            rawText = entry.rawText,
            parseResult = parseResult,
            editingId = entry.id,
            startTime = (entry as? TimelineEntry.Workout)?.value?.startedAt?.toLocalTime().orEmpty(),
            endTime = (entry as? TimelineEntry.Workout)?.value?.endedAt?.toLocalTime().orEmpty(),
            pendingRoutineTemplateId = (entry as? TimelineEntry.Workout)?.value?.routineTemplateId,
        )
    }

    fun updateWorkoutNotes(notes: String) = updateResult { result ->
        (result as? ParseResult.Workout)?.copy(notes = notes)
    }

    fun updateWorkoutSet(index: Int, set: ParsedSet) = updateResult { result ->
        (result as? ParseResult.Workout)?.copy(
            sets = result.sets.toMutableList().apply { this[index] = set },
        )
    }

    fun addWorkoutSet() = updateResult { result ->
        (result as? ParseResult.Workout)?.copy(
            sets = result.sets + ParsedSet("", null, null, null, Confidence.UNCERTAIN),
        )
    }

    fun addWorkoutSetAfter(index: Int, set: ParsedSet) = updateResult { result ->
        (result as? ParseResult.Workout)?.copy(
            sets = result.sets.toMutableList().apply {
                add(index + 1, set.copy(confidence = Confidence.CONFIDENT))
            },
        )
    }

    fun duplicateWorkoutSet(index: Int) = updateResult { result ->
        (result as? ParseResult.Workout)?.copy(
            sets = result.sets.toMutableList().apply { add(index + 1, result.sets[index]) },
        )
    }

    fun removeWorkoutSet(index: Int) = updateResult { result ->
        (result as? ParseResult.Workout)?.takeIf { it.sets.size > 1 }?.copy(
            sets = result.sets.toMutableList().apply { removeAt(index) },
        )
    }

    fun updateMealType(mealType: String) = updateResult { result ->
        (result as? ParseResult.Meal)?.copy(mealType = mealType)
    }

    fun updateMealItem(index: Int, item: ParsedMealItem) = updateResult { result ->
        (result as? ParseResult.Meal)?.copy(
            items = result.items.toMutableList().apply { this[index] = item },
        )
    }

    fun addMealItem() = updateResult { result ->
        (result as? ParseResult.Meal)?.copy(
            items = result.items + ParsedMealItem("", "", null, null, null, null, Confidence.UNCERTAIN),
        )
    }

    fun removeMealItem(index: Int) = updateResult { result ->
        (result as? ParseResult.Meal)?.takeIf { it.items.size > 1 }?.copy(
            items = result.items.toMutableList().apply { removeAt(index) },
        )
    }

    private fun updateResult(transform: (ParseResult) -> ParseResult?) {
        if (_uiState.value.isSaving) return
        _uiState.update { state ->
            state.parseResult?.let(transform)?.let {
                state.copy(parseResult = it, saveErrorMessage = null, confirmed = false)
            } ?: state
        }
    }

    fun onConfirmResult() {
        val currentState = _uiState.value
        val parseResult = currentState.parseResult ?: return
        if (currentState.isSaving || saveJob?.isActive == true) return

        val validationError = validate(parseResult)
        if (validationError != null) {
            _uiState.update { it.copy(saveErrorMessage = validationError) }
            return
        }
        _uiState.update { it.copy(isSaving = true, saveErrorMessage = null) }
        saveJob = viewModelScope.launch {
            val request = SaveParsedLogRequest(
                logType = currentState.logType,
                date = currentState.date,
                rawText = currentState.rawText,
                result = parseResult,
            )
            val timedWorkout = (parseResult as? ParseResult.Workout)?.let { workout ->
                currentState.toEnrichedInput(workout)
            }
            val result = currentState.editingId?.let { id ->
                when (val updateResult = updateLog(
                    UpdateLogInput(id, currentState.logType, currentState.date, currentState.rawText, parseResult),
                )) {
                    is GymResult.Success -> SaveParsedLogResult.Success(id)
                    is GymResult.Failure -> SaveParsedLogResult.Failure(updateResult.message)
                }
            } ?: timedWorkout?.let { input ->
                when (val saved = saveEnrichedWorkout(input)) {
                    is GymResult.Success -> SaveParsedLogResult.Success(saved.value)
                    is GymResult.Failure -> SaveParsedLogResult.Failure(saved.message)
                }
            } ?: parsedLogRepository.save(request)
            when (result) {
                is SaveParsedLogResult.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        parseResult = null,
                        rawText = "",
                        date = initialDate,
                        confirmed = true,
                        editingId = null,
                        startTime = "",
                        endTime = "",
                        pendingActivitySessionId = null,
                        pendingRoutineTemplateId = null,
                    )
                }

                is SaveParsedLogResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, saveErrorMessage = result.message)
                }
            }
        }
    }

    fun finishWorkoutNow() {
        if (_uiState.value.isSaving) return
        val state = _uiState.value
        val now = ZonedDateTime.now()
        val finishTime = runCatching {
            val start = LocalTime.parse(state.startTime, timeFormatter)
            val candidate = now.toLocalTime().withSecond(0).withNano(0)
            if (candidate.isAfter(start)) candidate else start.plusMinutes(1)
        }.getOrElse {
            now.toLocalTime().withSecond(0).withNano(0)
        }
        _uiState.update {
            it.copy(
                date = now.toLocalDate().toString(),
                endTime = finishTime.format(timeFormatter),
                saveErrorMessage = null,
            )
        }
        onConfirmResult()
    }


    private fun validate(result: ParseResult): String? = when (result) {
        is ParseResult.Workout -> when {
            result.sets.any { it.exerciseName.isBlank() } -> "Every set needs an exercise name"
            (_uiState.value.startTime.isNotBlank() || _uiState.value.endTime.isNotBlank()) &&
                _uiState.value.toTimeRange() == null -> "Enter valid start and end times"
            else -> null
        }
        is ParseResult.Meal -> if (result.items.any {
                it.foodName.isBlank() || it.quantityDescription.isBlank()
            }) {
            "Every meal item needs a food and quantity"
        } else null
    }

    private fun LogEntryUiState.toEnrichedInput(result: ParseResult.Workout): EnrichedWorkoutInput? {
        val range = toTimeRange() ?: return null
        return EnrichedWorkoutInput(
            date = date,
            rawText = rawText,
            result = result,
            startedAt = range.first.toString(),
            endedAt = range.second.toString(),
            activitySessionId = pendingActivitySessionId,
            routineTemplateId = pendingRoutineTemplateId,
        )
    }

    private fun LogEntryUiState.toTimeRange(): Pair<Instant, Instant>? {
        return runCatching {
            val localDate = LocalDate.parse(date)
            val zone = ZoneId.systemDefault()
            val start = localDate.atTime(LocalTime.parse(startTime, timeFormatter)).atZone(zone).toInstant()
            val end = localDate.atTime(LocalTime.parse(endTime, timeFormatter)).atZone(zone).toInstant()
            if (!end.isAfter(start)) return null
            start to end
        }.getOrNull()
    }

    private fun String.toLocalTime(): String? = runCatching {
        Instant.parse(this).atZone(ZoneId.systemDefault()).format(timeFormatter)
    }.getOrNull()

    private companion object {
        val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

private fun FoodOption.toParsedMealItem(servings: Double): ParsedMealItem {
    val safeServings = servings.takeIf { it > 0.0 } ?: 1.0
    return ParsedMealItem(
        foodName = name,
        quantityDescription = if (safeServings == 1.0) defaultUnit else "${safeServings.clean()} x $defaultUnit",
        caloriesKcal = caloriesKcal * safeServings,
        proteinG = proteinG * safeServings,
        carbsG = carbsG * safeServings,
        fatG = fatG * safeServings,
        confidence = Confidence.CONFIDENT,
    )
}

private fun Double.clean(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()
