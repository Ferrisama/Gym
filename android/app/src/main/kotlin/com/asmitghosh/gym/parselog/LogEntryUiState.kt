package com.asmitghosh.gym.parselog

import com.asmitghosh.gym.data.FoodCatalog
import com.asmitghosh.gym.data.FoodOption

data class LogEntryUiState(
    val logType: LogType = LogType.WORKOUT,
    val date: String = "",
    val rawText: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val saveErrorMessage: String? = null,
    val parseResult: ParseResult? = null,
    val quickMealItems: List<ParsedMealItem> = emptyList(),
    val foodSearchResults: List<FoodOption> = FoodCatalog.search(""),
    val isFoodSearchLoading: Boolean = false,
    val foodSearchMessage: String? = null,
    val confirmed: Boolean = false,
    val editingId: String? = null,
    val startTime: String = "",
    val endTime: String = "",
    val pendingActivitySessionId: String? = null,
    val pendingRoutineTemplateId: String? = null,
)
