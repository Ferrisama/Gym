package com.asmitghosh.gym.auth

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeAuthGateway(
    private var sessionExists: Boolean,
    private val signInFailure: Exception? = null,
) : AuthGateway {
    var awaitInitializationCalled = false
        private set
    var signInCalledWith: Pair<String, String>? = null
        private set

    override suspend fun awaitInitialization() {
        awaitInitializationCalled = true
    }

    override suspend fun hasValidSession(): Boolean = sessionExists

    override suspend fun signInWithPassword(email: String, password: String) {
        signInFailure?.let { throw it }
        signInCalledWith = email to password
        sessionExists = true
    }
}

class SessionBootstrapperTest {

    @Test
    fun `reuses an existing session without signing in`() = runTest {
        val gateway = FakeAuthGateway(sessionExists = true)
        val bootstrapper = SessionBootstrapper(
            authGateway = gateway,
        )

        val result = bootstrapper.ensureSession()

        assertEquals(BootstrapResult.Ready, result)
        assertTrue(gateway.awaitInitializationCalled)
        assertNull(gateway.signInCalledWith)
    }

    @Test
    fun `requests sign-in when no session exists`() = runTest {
        val gateway = FakeAuthGateway(sessionExists = false)
        val bootstrapper = SessionBootstrapper(
            authGateway = gateway,
        )

        val result = bootstrapper.ensureSession()

        assertEquals(BootstrapResult.NeedsSignIn, result)
        assertNull(gateway.signInCalledWith)
    }

    @Test
    fun `signs in with user supplied credentials`() = runTest {
        val gateway = FakeAuthGateway(sessionExists = false)
        val bootstrapper = SessionBootstrapper(authGateway = gateway)

        val result = bootstrapper.signIn(" user@example.com ", "password")

        assertEquals(BootstrapResult.Ready, result)
        assertEquals("user@example.com" to "password", gateway.signInCalledWith)
    }

    @Test
    fun `returns the authentication error when sign-in fails`() = runTest {
        val gateway = FakeAuthGateway(
            sessionExists = false,
            signInFailure = IllegalStateException("invalid credentials"),
        )
        val bootstrapper = SessionBootstrapper(
            authGateway = gateway,
        )

        val result = bootstrapper.signIn("user@example.com", "password")

        assertEquals(BootstrapResult.Failed("invalid credentials"), result)
    }

    @Test
    fun `uses a stable fallback when an authentication error has no message`() = runTest {
        val gateway = FakeAuthGateway(
            sessionExists = false,
            signInFailure = IllegalStateException(),
        )
        val bootstrapper = SessionBootstrapper(
            authGateway = gateway,
        )

        val result = bootstrapper.signIn("user@example.com", "password")

        assertEquals(BootstrapResult.Failed("Sign-in failed"), result)
    }
}
