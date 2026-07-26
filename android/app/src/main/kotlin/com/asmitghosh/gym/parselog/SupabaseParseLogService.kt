package com.asmitghosh.gym.parselog

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import java.io.IOException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val errorJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class ErrorResponseDto(val error: String)

fun createSupabaseParseLogService(client: SupabaseClient): ParseLogService {
    return ParseLogApiClient { requestBody ->
        try {
            val response = client.functions.invoke(
                function = "parse-log",
                body = requestBody,
                headers = Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                },
            )
            response.bodyAsText()
        } catch (exception: RestException) {
            throw ParseLogHttpException(
                statusCode = exception.statusCode,
                message = extractErrorMessage(exception.error),
            )
        } catch (exception: HttpRequestTimeoutException) {
            throw IOException("Request timed out", exception)
        } catch (exception: HttpRequestException) {
            throw IOException(exception.message, exception)
        }
    }
}

private fun extractErrorMessage(rawBody: String): String {
    return runCatching {
        errorJson.decodeFromString<ErrorResponseDto>(rawBody).error
    }.getOrDefault(rawBody.ifBlank { "Unknown server error" })
}
