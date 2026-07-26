package com.asmitghosh.gym.auth

import kotlinx.coroutines.CancellationException

class AccountCredentials(
    val email: String,
    val password: String,
)

sealed interface BootstrapResult {
    data object Ready : BootstrapResult
    data class Failed(val message: String) : BootstrapResult
}

class SessionBootstrapper(
    private val authGateway: AuthGateway,
    private val credentials: AccountCredentials,
) {
    suspend fun ensureSession(): BootstrapResult {
        return try {
            authGateway.awaitInitialization()
            if (!authGateway.hasValidSession()) {
                authGateway.signInWithPassword(credentials.email, credentials.password)
            }
            BootstrapResult.Ready
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            BootstrapResult.Failed(exception.message ?: "Sign-in failed")
        }
    }
}
