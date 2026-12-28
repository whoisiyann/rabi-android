package com.rabicheck.app.data.remote

import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

internal object SupabaseTownSource {
    suspend fun fetch(): List<TownDto> = withContext(Dispatchers.IO) {
        try {
            publicClient.from("towns").select(Columns.list("id", "display_name")) {
                order("display_name", Order.ASCENDING)
            }.decodeList<TownDto>()
        } catch (error: RestException) {
            throw IOException("Town directory returned HTTP ${error.response.status.value}")
        } catch (_: SerializationException) {
            throw IOException("Invalid town response")
        }
    }
}
