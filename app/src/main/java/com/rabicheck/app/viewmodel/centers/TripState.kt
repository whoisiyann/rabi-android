package com.rabicheck.app.viewmodel.centers

import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.RoadRoute
import com.rabicheck.app.data.model.distanceMeters
import com.rabicheck.app.data.model.isOffRoute

internal enum class LocationStatus {
    IDLE, REQUEST, PERMISSION, FINDING, DENIED, OFF, UNAVAILABLE, APPROXIMATE, READY, ROUTING, FAILED, OFFLINE
}

// Keep this trip in memory
internal data class TripState(
    val status: LocationStatus = LocationStatus.IDLE,
    val position: ClinicPoint? = null,
    val destination: Center? = null,
    val road: RoadRoute? = null,
    val lastStart: ClinicPoint? = null,
    val following: Boolean = false,
    val course: Float? = null,
    val accuracy: Double = 0.0,
) {
    val tracking get() = status in listOf(
        LocationStatus.FINDING, LocationStatus.READY, LocationStatus.APPROXIMATE, LocationStatus.ROUTING,
        LocationStatus.UNAVAILABLE,
    )

    // Avoid repeated requests near one spot
    fun needsRoute(): Boolean {
        val here = position ?: return false
        if (destination == null || status != LocationStatus.READY) return false
        if (lastStart == null) return true
        if (distanceMeters(lastStart, here) < 75) return false
        return road?.isOffRoute(here, accuracy) == true
    }
}
