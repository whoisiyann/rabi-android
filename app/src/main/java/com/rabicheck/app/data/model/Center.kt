package com.rabicheck.app.data.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId

internal enum class CenterType { ABTC, RHU }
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
    val verifiedAt: Instant,
    val hours: Map<DayOfWeek, List<IntRange>>,
    val vaccine: VaccineReport?,
    val point: ClinicPoint? = null,
) {
    fun statusAt(now: Instant): CenterStatus {
        val local = now.atZone(MANILA)
        val minute = local.hour * 60 + local.minute
        // Absent days are unknown. An explicitly empty schedule means closed.
        return CenterStatus(
            hours[local.dayOfWeek]?.any { minute in it },
            vaccine?.takeIf { now >= it.reportedAt && now < it.expiresAt },
        )
    }

    companion object {
        val MANILA: ZoneId = ZoneId.of("Asia/Manila")
    }
}
