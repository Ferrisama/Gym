package com.asmitghosh.gym.auth

interface AuthGateway {
    suspend fun awaitInitialization()
    suspend fun hasValidSession(): Boolean
    suspend fun signInWithPassword(email: String, password: String)
}
