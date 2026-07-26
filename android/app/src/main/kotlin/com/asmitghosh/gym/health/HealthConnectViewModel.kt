package com.asmitghosh.gym.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asmitghosh.gym.data.GymResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HealthConnectViewModel(
    private val gateway: HealthGateway,
    private val importActivities: suspend (List<HealthSessionImport>) -> GymResult<Int> = {
        GymResult.Failure("Health history import is unavailable")
    },
    private val onImported: () -> Unit = {},
) : ViewModel() {
    private val _uiState = MutableStateFlow(HealthUiState())
    val uiState: StateFlow<HealthUiState> = _uiState.asStateFlow()

    fun refresh() {
        if (_uiState.value.isLoading) return
        val availability = gateway.availability()
        _uiState.update {
            it.copy(availability = availability, isLoading = availability == HealthAvailability.AVAILABLE)
        }
        if (availability != HealthAvailability.AVAILABLE) return

        viewModelScope.launch {
            try {
                val permissions = gateway.grantedPermissions()
                _uiState.update { it.copy(grantedPermissions = permissions) }
                if (!permissions.containsAll(HealthConnectPermissions.required)) {
                    _uiState.update { it.copy(isLoading = false, summary = null) }
                    return@launch
                }
                when (val result = gateway.readDiagnostic()) {
                    is HealthReadResult.Success -> _uiState.update {
                        it.copy(isLoading = false, summary = result.summary, errorMessage = null)
                    }
                    is HealthReadResult.Failure -> _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.message)
                    }
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = exception.message ?: "Health Connect failed")
                }
            }
        }
    }

    fun onPermissionsResult(granted: Set<String>) {
        _uiState.update { it.copy(grantedPermissions = granted, errorMessage = null) }
        refresh()
    }

    fun importHistory() {
        val state = _uiState.value
        if (state.isImporting || !state.hasAllPermissions) return
        _uiState.update {
            it.copy(isImporting = true, importMessage = null, errorMessage = null)
        }
        viewModelScope.launch {
            when (val history = gateway.readHistoricalSessions()) {
                is HealthHistoryResult.Failure -> _uiState.update {
                    it.copy(isImporting = false, errorMessage = history.message)
                }
                is HealthHistoryResult.Success -> {
                    when (val result = importActivities(history.sessions)) {
                        is GymResult.Failure -> _uiState.update {
                            it.copy(isImporting = false, errorMessage = result.message)
                        }
                        is GymResult.Success -> {
                            _uiState.update {
                                it.copy(
                                    isImporting = false,
                                    importMessage = if (history.sessions.isEmpty()) {
                                        "No exercise sessions found in the previous 30 days"
                                    } else {
                                        "${result.value} sessions synced to History"
                                    },
                                )
                            }
                            onImported()
                        }
                    }
                }
            }
        }
    }
}
