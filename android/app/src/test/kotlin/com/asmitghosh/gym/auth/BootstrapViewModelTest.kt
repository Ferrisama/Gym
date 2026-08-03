package com.asmitghosh.gym.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private class MutableAuthGateway(
    var signInFailure: Exception? = null,
) : AuthGateway {
    var hasSession = false
    var signInAttempts = 0
        private set

    override suspend fun awaitInitialization() = Unit

    override suspend fun hasValidSession(): Boolean = hasSession

    override suspend fun signInWithPassword(email: String, password: String) {
        signInAttempts += 1
        signInFailure?.let { throw it }
        hasSession = true
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class BootstrapViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `moves to ready when session bootstrap succeeds`() = runTest {
        val gateway = MutableAuthGateway().apply { hasSession = true }

        val viewModel = createViewModel(gateway)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(BootstrapUiState.Ready, viewModel.uiState.value)
        assertEquals(0, gateway.signInAttempts)
    }

    @Test
    fun `shows the bootstrap error when sign-in fails`() = runTest {
        val gateway = MutableAuthGateway(IllegalStateException("invalid credentials"))

        val viewModel = createViewModel(gateway)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(BootstrapUiState.SignedOut, viewModel.uiState.value)

        viewModel.signIn("user@example.com", "password")
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(
            BootstrapUiState.Error("invalid credentials"),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `retry returns to loading and recovers after a transient failure`() = runTest {
        val gateway = MutableAuthGateway(IllegalStateException("network unavailable"))
        val viewModel = createViewModel(gateway)
        dispatcher.scheduler.advanceUntilIdle()
        viewModel.signIn("user@example.com", "password")
        dispatcher.scheduler.advanceUntilIdle()
        gateway.signInFailure = null

        viewModel.signIn("user@example.com", "password")
        assertEquals(BootstrapUiState.Loading, viewModel.uiState.value)
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(BootstrapUiState.Ready, viewModel.uiState.value)
        assertEquals(2, gateway.signInAttempts)
    }

    private fun createViewModel(gateway: AuthGateway): BootstrapViewModel {
        return BootstrapViewModel(
            SessionBootstrapper(
                authGateway = gateway,
            ),
        )
    }
}
