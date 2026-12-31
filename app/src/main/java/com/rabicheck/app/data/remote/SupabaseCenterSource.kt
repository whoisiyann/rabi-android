package com.rabicheck.app.data.remote

import io.github.jan.supabase.postgrest.postgrest
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Public clinic record
@Serializable
internal data class CenterDto(
    val id: String,
    val name: String,
    val type: String,
    val townId: String,
    val town: String,
    val address: String? = null,
    val verifiedAt: String? = null,
    val listingStatus: String = "VERIFIED",
    val sourceName: String? = null,
    val sourceUrl: String? = null,
    val checkedOn: String? = null,
    val hoursText: String? = null,
    val schedule: String? = null,
    val hours: JsonObject? = null,
    val vaccine: JsonElement? = null,
    val isSample: Boolean = false,
    val latitude: JsonElement? = null,
    val longitude: JsonElement? = null,
    val phone: JsonElement? = null,
    val eligible: JsonElement? = null,
)

@Serializable
internal data class VaccineDto(
    val status: String,
    val reportedAt: String,
    val expiresAt: String,
    val isStale: Boolean,
    val note: JsonElement? = null,
)

internal object SupabaseCenterSource {
    // Clinic page request
    suspend fun page(offset: Int): JsonObject = withContext(Dispatchers.IO) {
        try {
            val parameters = buildJsonObject {
                put("p_cursor", offset)
            }

            val response = publicClient.postgrest.rpc("list_centers", parameters)
            response.decodeAs<JsonObject>()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            throw IOException("Center directory unavailable")
        }
    }
}
