package com.asmitghosh.gym.parselog

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException

fun createSupabaseParsedLogRepository(client: SupabaseClient): ParsedLogRepository {
    return SaveParsedLogApiClient { parameters ->
        try {
            client.postgrest.rpc(
                function = "save_parsed_log",
                parameters = parameters,
            ).data
        } catch (exception: RestException) {
            throw SaveParsedLogHttpException(exception.statusCode, exception.error)
        } catch (exception: HttpRequestTimeoutException) {
            throw IOException("Request timed out", exception)
        } catch (exception: HttpRequestException) {
            throw IOException(exception.message, exception)
        }
    }
}
