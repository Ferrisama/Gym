package com.asmitghosh.gym.coach

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import java.io.IOException
import kotlinx.serialization.json.Json

private val coachJson = Json { ignoreUnknownKeys = true }

fun createSupabaseCoachService(client: SupabaseClient): CoachService {
    return CoachService { request ->
        try {
            val response = client.functions.invoke(
                function = "coach-summary",
                body = coachJson.encodeToString(CoachRequest.serializer(), request),
                headers = Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                },
            )
            coachJson.decodeFromString(CoachSummary.serializer(), response.bodyAsText())
        } catch (exception: RestException) {
            throw IOException(exception.error.ifBlank { "Coach request failed" }, exception)
        } catch (exception: HttpRequestTimeoutException) {
            throw IOException("Coach request timed out", exception)
        } catch (exception: HttpRequestException) {
            throw IOException(exception.message, exception)
        }
    }
}
