package com.asmitghosh.gym.data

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

private val foodSearchJson = Json { ignoreUnknownKeys = true }

@Serializable
private data class FoodSearchRequest(val query: String, val limit: Int = 12)

fun createSupabaseFoodSearchService(client: SupabaseClient): FoodSearchService {
    return FoodSearchService { query, limit ->
        try {
            val response = client.functions.invoke(
                function = "food-search",
                body = foodSearchJson.encodeToString(FoodSearchRequest(query, limit)),
                headers = Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                },
            )
            foodSearchJson.decodeFromString<List<FoodOption>>(response.bodyAsText())
        } catch (exception: RestException) {
            throw IOException(exception.error.ifBlank { "Food search failed" }, exception)
        } catch (exception: HttpRequestTimeoutException) {
            throw IOException("Food search timed out", exception)
        } catch (exception: HttpRequestException) {
            throw IOException(exception.message, exception)
        }
    }
}
