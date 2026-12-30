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

internal data class VaccineReport(val status: VaccineStatus, val reportedAt: Instant, val expiresAt: Instant)
internal data class CenterStatus(val open: Boolean? = null, val report: VaccineReport? = null)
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

        val report = currentVaccineReport(now)
        return CenterStatus(open = isOpen, report = report)
    }

    // Current vaccine report
    private fun currentVaccineReport(now: Instant): VaccineReport? {
        if (vaccine == null) return null
        if (now < vaccine.reportedAt) return null
        if (now >= vaccine.expiresAt) return null
        return vaccine
    }

    companion object {
        val MANILA: ZoneId = ZoneId.of("Asia/Manila")
    }
}
