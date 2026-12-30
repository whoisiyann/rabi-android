package com.rabicheck.app.data.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class RoadRoute(
    val points: List<ClinicPoint>,
    val distanceMeters: Double,
    val durationSeconds: Double,
)

private const val EARTH_RADIUS_METERS = 6_371_000.0
private const val REROUTE_METERS = 75.0

// Measure direct distance between places
internal fun distanceMeters(first: ClinicPoint, second: ClinicPoint): Double {
    val north = sin(Math.toRadians(second.latitude - first.latitude) / 2)
    val east = sin(Math.toRadians(second.longitude - first.longitude) / 2)
    val scale = cos(Math.toRadians(first.latitude)) * cos(Math.toRadians(second.latitude))
    val haversine = north * north + scale * east * east
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
}

// Allow for uncertain locations
internal fun RoadRoute.isOffRoute(position: ClinicPoint, accuracyMeters: Double): Boolean {
    if (!accuracyMeters.isFinite() || accuracyMeters < 0 || points.size < 2) return false
    val limit = maxOf(REROUTE_METERS, 2 * accuracyMeters)
    val northScale = Math.toRadians(1.0) * EARTH_RADIUS_METERS
    val eastScale = northScale * cos(Math.toRadians(position.latitude))

    // Check each stretch of road
    for (index in 1 until points.size) {
        val start = points[index - 1]
        val end = points[index]
        val x = (position.longitude - start.longitude) * eastScale
        val y = (position.latitude - start.latitude) * northScale
        val dx = (end.longitude - start.longitude) * eastScale
        val dy = (end.latitude - start.latitude) * northScale
        val lengthSquared = dx * dx + dy * dy

        // Find the closest road point
        val fraction = if (lengthSquared == 0.0) 0.0 else ((x * dx + y * dy) / lengthSquared).coerceIn(0.0, 1.0)
        val east = x - fraction * dx
        val north = y - fraction * dy
        if (east * east + north * north <= limit * limit) return false
    }
    return true
}
