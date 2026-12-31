package com.rabicheck.app.data.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class RoadRoute(
    val points: List<ClinicPoint>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val steps: List<RoadStep> = emptyList(),
) {
    // Follow the closest road segment
    fun currentStep(position: ClinicPoint): RoadStep? {
        if (steps.isEmpty()) return null
        if (distanceMeters(position, points.last()) <= 1.0 && steps.last().type == "arrive") {
            return steps.last()
        }
        var nearest = Double.MAX_VALUE
        var along = 0.0
        var total = 0.0
        for (i in 1 until points.size) {
            val start = points[i - 1]
            val end = points[i]
            val length = distanceMeters(start, end)
            if (length == 0.0) continue
            val a = distanceMeters(position, start)
            val b = distanceMeters(position, end)
            val progress = ((a * a + length * length - b * b) / (2 * length)).coerceIn(0.0, length)
            val distance = a * a - progress * progress
            if (distance < nearest) {
                nearest = distance
                along = total + progress
            }
            total += length
        }
        var remaining = along * distanceMeters / total.coerceAtLeast(1.0)
        for (step in steps) {
            if (remaining < step.meters) return step.copy(meters = step.meters - remaining)
            remaining -= step.meters
        }
        return steps.last()
    }
}

internal data class RoadStep(val type: String, val modifier: String, val name: String, val meters: Double)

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
