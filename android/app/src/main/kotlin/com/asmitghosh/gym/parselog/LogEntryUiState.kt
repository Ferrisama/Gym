package com.asmitghosh.gym.parselog

data class LogEntryUiState(
    val logType: LogType = LogType.WORKOUT,
    val date: String = "",
    val rawText: String = "",
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val saveErrorMessage: String? = null,
    val parseResult: ParseResult? = null,
    val confirmed: Boolean = false,
    val editingId: String? = null,
)
