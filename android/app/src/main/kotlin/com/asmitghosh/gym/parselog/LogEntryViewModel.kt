package com.asmitghosh.gym.parselog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asmitghosh.gym.data.GymResult
import com.asmitghosh.gym.data.TimelineEntry
import com.asmitghosh.gym.data.UpdateLogInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LogEntryViewModel(
    private val parseLogService: ParseLogService,
    private val parsedLogRepository: ParsedLogRepository,
    private val updateLog: suspend (UpdateLogInput) -> GymResult<Unit> = {
        GymResult.Failure("Editing is unavailable")
    },
    private val initialDate: String,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LogEntryUiState(date = initialDate))
    val uiState: StateFlow<LogEntryUiState> = _uiState.asStateFlow()

    private var parseJob: Job? = null
    private var saveJob: Job? = null

    fun onLogTypeChange(logType: LogType) {
        if (_uiState.value.isLoading || _uiState.value.isSaving) return
        _uiState.update {
            it.copy(logType = logType, errorMessage = null, confirmed = false)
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
        _uiState.update { it.copy(parseResult = null, editingId = null, saveErrorMessage = null) }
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

    fun onStructuredWorkout() {
        val state = _uiState.value
        if (state.isLoading || state.isSaving) return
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
            )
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
            val result = currentState.editingId?.let { id ->
                when (val updateResult = updateLog(
                    UpdateLogInput(id, currentState.logType, currentState.date, currentState.rawText, parseResult),
                )) {
                    is GymResult.Success -> SaveParsedLogResult.Success(id)
                    is GymResult.Failure -> SaveParsedLogResult.Failure(updateResult.message)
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
                    )
                }

                is SaveParsedLogResult.Failure -> _uiState.update {
                    it.copy(isSaving = false, saveErrorMessage = result.message)
                }
            }
        }
    }

    private fun validate(result: ParseResult): String? = when (result) {
        is ParseResult.Workout -> if (result.sets.any { it.exerciseName.isBlank() }) {
            "Every set needs an exercise name"
        } else null
        is ParseResult.Meal -> if (result.items.any {
                it.foodName.isBlank() || it.quantityDescription.isBlank()
            }) {
            "Every meal item needs a food and quantity"
        } else null
    }
}
