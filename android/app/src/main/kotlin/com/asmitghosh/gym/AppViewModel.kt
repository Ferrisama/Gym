package com.asmitghosh.gym

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.asmitghosh.gym.coach.CoachRequestBuilder
import com.asmitghosh.gym.coach.CoachService
import com.asmitghosh.gym.coach.CoachSummary
import com.asmitghosh.gym.data.BiomarkerInput
import com.asmitghosh.gym.data.GymRepository
import com.asmitghosh.gym.data.GymResult
import com.asmitghosh.gym.data.GymSnapshot
import com.asmitghosh.gym.data.ProfileInput
import com.asmitghosh.gym.data.ProgramInput
import com.asmitghosh.gym.data.WorkoutRoutineInput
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
    val isCoachLoading: Boolean = false,
    val errorMessage: String? = null,
    val coachErrorMessage: String? = null,
    val successMessage: String? = null,
    val coachSummary: CoachSummary? = null,
)

class AppViewModel(
    private val repository: GymRepository,
    private val coachService: CoachService? = null,
) : ViewModel() {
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

    fun saveRoutine(input: WorkoutRoutineInput) = mutate("Routine saved") {
        when (val result = repository.saveRoutine(input)) {
            is GymResult.Success -> GymResult.Success(Unit)
            is GymResult.Failure -> result
        }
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

    fun unlinkWorkoutActivity(workoutId: String) = mutate("Sensor session unlinked") {
        repository.unlinkWorkoutActivity(workoutId)
    }

    fun refreshCoach() {
        val service = coachService ?: run {
            _uiState.update { it.copy(coachErrorMessage = "AI coach is not configured") }
            return
        }
        if (_uiState.value.isCoachLoading) return
        val request = CoachRequestBuilder.build(_uiState.value.snapshot, java.time.LocalDate.now())
        _uiState.update { it.copy(isCoachLoading = true, coachErrorMessage = null) }
        viewModelScope.launch {
            try {
                val summary = service.summarize(request)
                _uiState.update {
                    it.copy(isCoachLoading = false, coachSummary = summary, coachErrorMessage = null)
                }
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(
                        isCoachLoading = false,
                        coachErrorMessage = exception.message ?: "AI coach failed",
                    )
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(successMessage = null, errorMessage = null, coachErrorMessage = null) }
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
