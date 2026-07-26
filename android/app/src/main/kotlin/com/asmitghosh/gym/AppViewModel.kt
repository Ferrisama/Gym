package com.asmitghosh.gym

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asmitghosh.gym.data.BiomarkerInput
import com.asmitghosh.gym.data.GymRepository
import com.asmitghosh.gym.data.GymResult
import com.asmitghosh.gym.data.GymSnapshot
import com.asmitghosh.gym.data.ProfileInput
import com.asmitghosh.gym.data.ProgramInput
import com.asmitghosh.gym.parselog.LogType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppUiState(
    val snapshot: GymSnapshot = GymSnapshot(),
    val isLoading: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
)

class AppViewModel(private val repository: GymRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    fun refresh() {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch { loadSnapshot() }
    }

    fun deleteLog(id: String, logType: LogType) = mutate("Entry deleted") {
        repository.deleteLog(id, logType)
    }

    fun saveProfile(input: ProfileInput) = mutate("Profile saved") {
        repository.saveProfile(input)
    }

    fun saveProgram(input: ProgramInput) = mutate("Program saved") {
        repository.saveProgram(input)
    }

    fun saveBiomarker(input: BiomarkerInput) = mutate("Biomarker saved") {
        repository.saveBiomarker(input)
    }

    fun setActiveProgram(id: String) = mutate("Active program updated") {
        repository.setActiveProgram(id)
    }

    fun saveGymEquipment(equipmentKeys: Set<String>) = mutate("Gym equipment saved") {
        repository.saveGymEquipment(equipmentKeys)
    }

    fun clearMessage() {
        _uiState.update { it.copy(successMessage = null, errorMessage = null) }
    }

    private fun mutate(successMessage: String, request: suspend () -> GymResult<Unit>) {
        if (_uiState.value.isMutating) return
        _uiState.update { it.copy(isMutating = true, errorMessage = null, successMessage = null) }
        viewModelScope.launch {
            when (val result = request()) {
                is GymResult.Success -> {
                    _uiState.update { it.copy(successMessage = successMessage) }
                    loadSnapshot()
                }
                is GymResult.Failure -> _uiState.update {
                    it.copy(isMutating = false, errorMessage = result.message)
                }
            }
        }
    }

    private suspend fun loadSnapshot() {
        when (val result = repository.loadSnapshot()) {
            is GymResult.Success -> _uiState.update {
                it.copy(snapshot = result.value, isLoading = false, isMutating = false)
            }
            is GymResult.Failure -> _uiState.update {
                it.copy(isLoading = false, isMutating = false, errorMessage = result.message)
            }
        }
    }
}
