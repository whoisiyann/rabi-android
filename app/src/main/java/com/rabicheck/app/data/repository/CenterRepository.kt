package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.PublicListing
import com.rabicheck.app.data.model.Pangasinan
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.model.VaccineNote
import com.rabicheck.app.data.model.VaccineReport
import com.rabicheck.app.data.model.VaccineStatus
import com.rabicheck.app.data.remote.CenterDto
import com.rabicheck.app.data.remote.SupabaseCenterSource
import com.rabicheck.app.data.remote.VaccineDto
import java.io.IOException
import java.time.DayOfWeek
import java.time.Duration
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
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

private val json = Json { ignoreUnknownKeys = true }
private val days = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
private val timePattern = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")
private val phonePattern = Regex("[+]?[0-9() -]{5,40}")

internal class CenterRepository(
    private val fetch: suspend (Int) -> JsonObject = SupabaseCenterSource::page,
) {
    // Full clinic directory
    suspend fun load(): List<Center> {
        val centers = linkedMapOf<String, Center>()
        var offset = 0
        while (true) {
            val page = fetch(offset)
            val rows = page["items"]
            if (rows !is JsonArray) {
                throw IOException("Invalid directory")
            }

            for (item in rows) {
                val details = item.decode<CenterDto>() ?: continue
                val center = details.toCenter() ?: continue
                centers[center.id] = center
            }

            val cursor = page["nextCursor"]
            if (cursor == JsonNull) {
                val receivedRows = offset != 0 || rows.isNotEmpty()
                if (centers.isEmpty() && receivedRows) {
                    throw IOException("Unreadable directory")
                }
                return centers.values.toList()
            }

            val nextOffset = (cursor as? JsonPrimitive)?.intOrNull
            if (nextOffset == null || nextOffset <= offset || nextOffset != offset + rows.size) {
                throw IOException("Invalid directory cursor")
            }
            offset = nextOffset
        }
    }
}

// Directory response parsing
private inline fun <reified T> JsonElement.decode(): T? = try {
    json.decodeFromJsonElement<T>(this)
} catch (_: SerializationException) {
    null
}

// Public listing validation
private fun CenterDto.toCenter(): Center? {
    if (isSample || id.isBlank() || name.isBlank()) return null
    if (townId.isBlank() || town.isBlank()) return null

    val centerType = CenterType.entries.find { option -> option.name == type } ?: return null
    val listing = when (listingStatus) {
        "LISTED" -> readListing() ?: return null
        "VERIFIED" -> null
        else -> return null
    }

    // Only confirmed clinics can accept referrals
    val confirmed = listing == null
    val verifiedTime = if (confirmed) verifiedAt?.instant() ?: return null else null
    if (confirmed && address.isNullOrBlank()) return null
    val vaccineDetails = if (confirmed) vaccine?.decode<VaccineDto>() else null

    return Center(
        id = id,
        name = name,
        type = centerType,
        town = Town(townId, town),
        address = address.orEmpty(),
        listing = listing,
        verifiedAt = verifiedTime,
        hours = if (confirmed) weeklyHours() else emptyMap(),
        vaccine = vaccineDetails?.report(),
        point = publicPoint(),
        phone = publicPhone(),
        eligible = confirmed && centerType == CenterType.ABTC && eligible is JsonPrimitive &&
            !eligible.isString && eligible.booleanOrNull == true,
    )
}

// Require a dated public source
private fun CenterDto.readListing(): PublicListing? {
    if (sourceName.isNullOrBlank() || sourceUrl.isNullOrBlank() || checkedOn == null) return null
    val source = runCatching { java.net.URI(sourceUrl) }.getOrNull() ?: return null
    if (source.scheme != "https" || source.host.isNullOrBlank() || source.userInfo != null) return null
    val date = try {
        java.time.LocalDate.parse(checkedOn)
    } catch (_: DateTimeParseException) {
        return null
    }
    return PublicListing(sourceName, sourceUrl, date, hoursText, schedule)
}

// Check the public phone number
private fun CenterDto.publicPhone(): String? {
    if (phone !is JsonPrimitive || !phone.isString) return null
    val number = phone.content.trim()
    if (!phonePattern.matches(number)) return null
    return number.takeIf { it.count(Char::isDigit) in 5..15 }
}

// Weekly clinic schedule
private fun CenterDto.weeklyHours(): Map<DayOfWeek, List<IntRange>> {
    val openingHours = hours ?: return emptyMap()
    val schedule = mutableMapOf<DayOfWeek, List<IntRange>>()
    for ((index, day) in days.withIndex()) {
        val slots = openingHours[day]
        if (slots !is JsonArray) continue

        val intervals = slots.intervals() ?: continue
        val dayOfWeek = DayOfWeek.of(index + 1)
        schedule[dayOfWeek] = intervals
    }
    return schedule
}

// Public location validation
private fun CenterDto.publicPoint(): ClinicPoint? {
    // Keep addresses without map pins
    val clinicLatitude = readCoordinate(latitude) ?: return null
    val clinicLongitude = readCoordinate(longitude) ?: return null
    val point = ClinicPoint(clinicLatitude, clinicLongitude)
    // Pangasinan pins only
    if (!Pangasinan.contains(point)) return null
    return point
}

// Map coordinate parsing
private fun readCoordinate(value: JsonElement?): Double? {
    if (value !is JsonPrimitive || value.isString) return null
    return value.doubleOrNull
}

// Vaccine report validation
private fun VaccineDto.report(): VaccineReport? {
    val vaccineStatus = VaccineStatus.entries.find { option -> option.name == status } ?: return null
    val reportTime = reportedAt.instant() ?: return null
    val expiryTime = expiresAt.instant() ?: return null
    if (expiryTime <= reportTime || Duration.between(reportTime, expiryTime) > Duration.ofHours(24)) return null
    // Only display approved public notes
    val code = (note as? JsonPrimitive)?.content
    val message = VaccineNote.entries.find { it.name == code }?.takeIf {
        !isStale && when (it) {
            VaccineNote.SUPPLY_CONFIRMED -> vaccineStatus == VaccineStatus.AVAILABLE
            VaccineNote.CALL_FIRST -> vaccineStatus == VaccineStatus.LIMITED
            VaccineNote.CHECK_ALTERNATIVES -> vaccineStatus == VaccineStatus.OUT_OF_STOCK
            VaccineNote.NO_CURRENT_REPORT -> vaccineStatus == VaccineStatus.UNKNOWN
        }
    }
    return VaccineReport(vaccineStatus, reportTime, expiryTime, message, isStale)
}

// Verification timestamp parsing
private fun String.instant(): Instant? = try {
    OffsetDateTime.parse(this).toInstant()
} catch (_: DateTimeParseException) {
    null
}

// Opening interval validation
private fun JsonArray.intervals(): List<IntRange>? {
    val intervals = mutableListOf<IntRange>()
    var previousEnd = 0
    for (slot in this) {
        if (slot !is JsonArray || slot.size != 2) return null
        val start = slot[0].minutes() ?: return null
        val closingTime = slot[1]
        val end = if (closingTime == JsonPrimitive("24:00")) {
            24 * 60
        } else {
            closingTime.minutes()
        }
        if (end == null || start < previousEnd || end <= start) return null

        intervals.add(start until end)
        previousEnd = end
    }
    return intervals
}

// Minutes since midnight
private fun JsonElement.minutes(): Int? {
    if (this !is JsonPrimitive) return null
    val text = content
    if (!timePattern.matches(text)) return null

    val hours = text.take(2).toInt()
    val minutes = text.takeLast(2).toInt()
    return hours * 60 + minutes
}
