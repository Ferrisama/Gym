package com.asmitghosh.gym.auth

import kotlinx.coroutines.CancellationException

sealed interface BootstrapResult {
    data object Ready : BootstrapResult
    data object NeedsSignIn : BootstrapResult
    data class Failed(val message: String) : BootstrapResult
}

class SessionBootstrapper(
    private val authGateway: AuthGateway,
) {
    suspend fun ensureSession(): BootstrapResult {
        return try {
            authGateway.awaitInitialization()
            if (!authGateway.hasValidSession()) {
                return BootstrapResult.NeedsSignIn
            }
            BootstrapResult.Ready
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            BootstrapResult.Failed(exception.message ?: "Session check failed")
        }
    }

    suspend fun signIn(email: String, password: String): BootstrapResult {
        return try {
            authGateway.signInWithPassword(email.trim(), password)
            BootstrapResult.Ready
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            BootstrapResult.Failed(exception.message ?: "Sign-in failed")
        }
    }
}
