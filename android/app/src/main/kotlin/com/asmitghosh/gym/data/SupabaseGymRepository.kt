package com.asmitghosh.gym.data

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException

fun createSupabaseGymRepository(client: SupabaseClient): GymRepository {
    return RpcGymRepository { function, parameters ->
        try {
            client.postgrest.rpc(function, parameters).data
        } catch (exception: RestException) {
            throw IOException("${exception.statusCode}: ${exception.error}", exception)
        } catch (exception: HttpRequestTimeoutException) {
            throw IOException("Request timed out", exception)
        } catch (exception: HttpRequestException) {
            throw IOException(exception.message, exception)
        }
    }
}
