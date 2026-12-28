package com.rabicheck.app.data.remote

import io.github.jan.supabase.postgrest.postgrest
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put

@Serializable
internal data class ReleaseDto(
    val id: String,
    val kind: String,
    val topic: String,
    val guideId: String? = null,
    val locale: String,
    val title: String,
    val body: Body,
    val sources: List<Source>,
    val reviewDate: String? = null,
    val publishedAt: String? = null,
    val validThrough: String? = null,
) {
    @Serializable
    data class Body(val text: String? = null, val items: List<Item> = emptyList())

    @Serializable
    data class Item(val kind: String, val instruction: String, val title: String? = null)

    @Serializable
    data class Source(val title: String, val url: String, val section: String)
}

internal object SupabasePostsSource {
    private val json = Json { ignoreUnknownKeys = true }

    // Retain each row's position for the RPC cursor, even when it cannot be decoded.
    internal fun decode(rows: JsonArray): List<ReleaseDto?> = rows.map { row ->
        try {
            json.decodeFromJsonElement<ReleaseDto>(row)
        } catch (_: SerializationException) {
            null
        }
    }

    suspend fun posts(locale: String, offset: Int) = read("list_posts", locale, offset)

    suspend fun guides(locale: String, topic: String, offset: Int) =
        read("list_guides", locale, offset, topic)

    private suspend fun read(
        function: String,
        locale: String,
        offset: Int,
        topic: String? = null,
    ): List<ReleaseDto?> = withContext(Dispatchers.IO) {
        val parameters = buildJsonObject {
            put("p_locale", locale)
            put("p_cursor", offset)
            if (topic != null) put("p_topic", topic)
        }
        try {
            decode(publicClient.postgrest.rpc(function, parameters).decodeAs<JsonArray>())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            throw IOException("Health Office releases unavailable")
        }
    }
}
