package com.rabicheck.app.data.remote

import com.rabicheck.app.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException

internal object SupabaseTownSource {
    private val client by lazy {
        if (BuildConfig.SUPABASE_URL.isEmpty() || BuildConfig.SUPABASE_PUBLISHABLE_KEY.isEmpty()) {
            throw IOException("Supabase is not configured")
        }
        createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) {
            defaultLogLevel = LogLevel.NONE
            install(Postgrest)
        }
    }

    suspend fun fetch(): List<TownDto> = withContext(Dispatchers.IO) {
        try {
            client.from("towns").select(Columns.list("id", "display_name")) {
                order("display_name", Order.ASCENDING)
            }.decodeList<TownDto>()
        } catch (error: RestException) {
            throw IOException("Town directory returned HTTP ${error.response.status.value}")
        } catch (_: SerializationException) {
            throw IOException("Invalid town response")
        }
    }
}
