package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.model.VaccineReport
import com.rabicheck.app.data.model.VaccineStatus
import com.rabicheck.app.data.remote.CenterDto
import com.rabicheck.app.data.remote.SupabaseCenterSource
import com.rabicheck.app.data.remote.VaccineDto
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

private val json = Json { ignoreUnknownKeys = true }
private val days = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
private val time = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")

internal class CenterRepository(
    private val fetch: suspend (Int) -> JsonObject = SupabaseCenterSource::page,
) {
    suspend fun load(): List<Center> {
        val centers = linkedMapOf<String, Center>()
        var offset = 0
        while (true) {
            val page = fetch(offset)
            val rows = page["items"] as? JsonArray ?: throw IOException("Invalid directory")
            for (item in rows) {
                val center = item.decode<CenterDto>()?.toCenter() ?: continue
                centers[center.id] = center
            }
            val cursor = page["nextCursor"]
            if (cursor == JsonNull) {
                if (centers.isEmpty() && (offset != 0 || rows.isNotEmpty())) {
                    throw IOException("Unreadable directory")
                }
                return centers.values.toList()
            }
            offset = (cursor as? JsonPrimitive)?.intOrNull?.takeIf { it > offset && it == offset + rows.size }
                ?: throw IOException("Invalid directory cursor")
        }
    }
}

private inline fun <reified T> JsonElement.decode(): T? = try {
    json.decodeFromJsonElement<T>(this)
} catch (_: SerializationException) {
    null
}

private fun CenterDto.toCenter(): Center? {
    if (isSample || listOf(id, name, townId, town, address).any(String::isBlank)) return null
    val kind = CenterType.entries.find { it.name == type } ?: return null
    val verified = verifiedAt.instant() ?: return null
    val schedule = days.mapIndexedNotNull { index, day ->
        (hours?.get(day) as? JsonArray)?.intervals()?.let { DayOfWeek.of(index + 1) to it }
    }.toMap()
    return Center(id, name, kind, Town(townId, town), address, verified, schedule,
        vaccine?.decode<VaccineDto>()?.report(), publicPoint())
}

// The public view masks unverified pairs. Reject broken or out-of-region points independently of the address.
private fun CenterDto.publicPoint(): ClinicPoint? {
    fun number(value: JsonElement?) = (value as? JsonPrimitive)?.takeUnless { it.isString }?.doubleOrNull
    val lat = number(latitude) ?: return null
    val lon = number(longitude) ?: return null
    return ClinicPoint(lat, lon).takeIf(Pangasinan::contains)
}

private fun VaccineDto.report(): VaccineReport? {
    if (isStale) return null
    val value = VaccineStatus.entries.find { it.name == status } ?: return null
    return VaccineReport(value, reportedAt.instant() ?: return null, expiresAt.instant() ?: return null)
}

private fun String.instant(): Instant? = try {
    OffsetDateTime.parse(this).toInstant()
} catch (_: DateTimeParseException) {
    null
}

private fun JsonArray.intervals(): List<IntRange>? {
    var lastEnd = 0
    return map { slot ->
        if (slot !is JsonArray || slot.size != 2) return null
        val start = slot[0].minutes() ?: return null
        val end = if (slot[1] == JsonPrimitive("24:00")) 1440 else slot[1].minutes() ?: return null
        if (start < lastEnd || end <= start) return null
        lastEnd = end
        start until end
    }
}

private fun JsonElement.minutes(): Int? {
    val text = (this as? JsonPrimitive)?.content ?: return null
    if (!time.matches(text)) return null
    return text.take(2).toInt() * 60 + text.takeLast(2).toInt()
}
