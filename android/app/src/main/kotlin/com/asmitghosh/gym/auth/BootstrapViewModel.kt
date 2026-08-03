package com.asmitghosh.gym.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface BootstrapUiState {
    data object Loading : BootstrapUiState
    data object SignedOut : BootstrapUiState
    data object Ready : BootstrapUiState
    data class Error(val message: String) : BootstrapUiState
}

class BootstrapViewModel(
    private val sessionBootstrapper: SessionBootstrapper,
) : ViewModel() {

    private val _uiState = MutableStateFlow<BootstrapUiState>(BootstrapUiState.Loading)
    val uiState: StateFlow<BootstrapUiState> = _uiState.asStateFlow()

    private var bootstrapJob: Job? = null

    init {
        retry()
    }

    fun retry() {
        if (bootstrapJob?.isActive == true) return

        _uiState.value = BootstrapUiState.Loading
        bootstrapJob = viewModelScope.launch {
            _uiState.value = when (val result = sessionBootstrapper.ensureSession()) {
                BootstrapResult.Ready -> BootstrapUiState.Ready
                BootstrapResult.NeedsSignIn -> BootstrapUiState.SignedOut
                is BootstrapResult.Failed -> BootstrapUiState.Error(result.message)
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (bootstrapJob?.isActive == true) return

        if (email.isBlank() || password.isBlank()) {
            _uiState.value = BootstrapUiState.Error("Enter your email and password")
            return
        }

        _uiState.value = BootstrapUiState.Loading
        bootstrapJob = viewModelScope.launch {
            _uiState.value = when (val result = sessionBootstrapper.signIn(email, password)) {
                BootstrapResult.Ready -> BootstrapUiState.Ready
                BootstrapResult.NeedsSignIn -> BootstrapUiState.SignedOut
                is BootstrapResult.Failed -> BootstrapUiState.Error(result.message)
            }
        }
    }
}
