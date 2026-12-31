package com.rabicheck.app.data.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

internal enum class CenterType { ABTC, RHU, PRIVATE_ABC }

// Show where clinic details came from
internal data class PublicListing(
    val sourceName: String,
    val sourceUrl: String,
    val checkedOn: java.time.LocalDate,
    val hoursText: String?,
    val schedule: String?,
)
internal enum class VaccineStatus { AVAILABLE, LIMITED, OUT_OF_STOCK, UNKNOWN }

internal enum class VaccineNote { SUPPLY_CONFIRMED, CALL_FIRST, CHECK_ALTERNATIVES, NO_CURRENT_REPORT }

internal data class VaccineReport(
    val status: VaccineStatus,
    val reportedAt: Instant,
    val expiresAt: Instant,
    val note: VaccineNote? = null,
    val isStale: Boolean = false,
)

internal data class CenterStatus(
    val open: Boolean? = null,
    val report: VaccineReport? = null,
    val lastReportAt: Instant? = report?.reportedAt,
    val reportUnavailable: Boolean = false,
)
internal data class ClinicPoint(val latitude: Double, val longitude: Double)

internal data class Center(
    val id: String,
    val name: String,
    val type: CenterType,
    val town: Town,
    val address: String,
    val verifiedAt: Instant?,
    val hours: Map<DayOfWeek, List<IntRange>>,
    val vaccine: VaccineReport?,
    val point: ClinicPoint? = null,
    val phone: String? = null,
    val eligible: Boolean = false,
    val listing: PublicListing? = null,
) {
    // Clinic status check
    fun statusAt(now: Instant): CenterStatus {
        if (listing != null || verifiedAt == null) return CenterStatus()
        val manilaTime = now.atZone(MANILA)
        val minutesSinceMidnight = manilaTime.hour * 60 + manilaTime.minute
        val todayHours = hours[manilaTime.dayOfWeek]

        val isOpen = if (todayHours == null) {
            // Unknown opening hours
            null
        } else {
            // Closed without intervals
            todayHours.any { interval -> minutesSinceMidnight in interval }
        }

        // Retain only the expired timestamp
        val latest = vaccine?.takeIf { now >= it.reportedAt }
        val current = latest?.takeIf { !it.isStale && now < it.expiresAt }
        return CenterStatus(isOpen, current, latest?.reportedAt)
    }

    companion object {
        val MANILA: ZoneId = ZoneId.of("Asia/Manila")
    }
}
