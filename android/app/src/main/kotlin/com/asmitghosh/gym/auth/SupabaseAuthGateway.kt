package com.asmitghosh.gym.auth

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus

class SupabaseAuthGateway(client: SupabaseClient) : AuthGateway {

    private val auth: Auth = client.auth

    override suspend fun awaitInitialization() {
        auth.awaitInitialization()
    }

    override suspend fun hasValidSession(): Boolean {
        return auth.sessionStatus.value is SessionStatus.Authenticated
    }

    override suspend fun signInWithPassword(email: String, password: String) {
        auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }
}
