package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import kotlin.math.abs
import kotlin.math.roundToInt

// Check province zoom
internal fun isProvinceOverview(zoom: Double, minimum: Double) = zoom <= minimum + 0.001

internal data class PinGroup(val x: Int, val y: Int, val ids: MutableList<String>)

// Leave room for scrolling
internal fun streetMapHeight(preferred: Int, available: Int, header: Int, target: Int): Int {
    val belowHeader = maxOf(available - header, 3 * target)
    val scrollLimit = maxOf(target, available - target)
    return minOf(preferred, belowHeader, scrollLimit)
}

// Group overlapping pins
internal fun groupPins(
    pins: Map<String, ClinicPoint>,
    target: Int,
    width: Int = Int.MAX_VALUE,
    height: Int = Int.MAX_VALUE,
    project: (ClinicPoint) -> Pair<Int, Int>,
): List<PinGroup> {
    val groups = mutableListOf<PinGroup>()
    for ((id, point) in pins) {
        val (x, y) = project(point)
        if (x !in 0 until width || y !in 0 until height) continue
        val overlap = groups.find { group ->
            abs(group.x - x) < target && abs(group.y - y) < target
        }
        if (overlap == null) {
            groups.add(PinGroup(x, y, mutableListOf(id)))
        } else {
            overlap.ids.add(id)
        }
    }
    return groups
}

// Scale longitude for Pangasinan
internal class MapViewport private constructor(
    private val width: Int,
    private val height: Int,
    private val target: Int,
    private val center: ClinicPoint,
    private val scale: Double,
) {
    // Get horizontal position
    fun x(longitude: Double): Int {
        val offset = (longitude - center.longitude) * scale * ASPECT
        return (width / 2.0 + offset).roundToInt()
    }

    // Get vertical position
    fun y(latitude: Double): Int {
        val offset = (latitude - center.latitude) * scale
        return (height / 2.0 - offset).roundToInt()
    }

    // Get map latitude
    fun latitude(y: Float) = center.latitude - (y - height / 2.0) / scale

    // Group clinic pins
    fun groups(pins: Map<String, ClinicPoint>) = groupPins(pins, target) { point ->
        x(point.longitude) to y(point.latitude)
    }

    companion object {
        private const val ASPECT = 0.961

        // Fit province within map
        fun province(width: Int, height: Int, target: Int): MapViewport = with(Pangasinan) {
            val center = ClinicPoint((north + south) / 2, (east + west) / 2)
            val horizontalScale = (width - target).coerceAtLeast(1) / ((east - west) * ASPECT)
            val verticalScale = (height - target).coerceAtLeast(1) / (north - south)
            val scale = minOf(horizontalScale, verticalScale)
            MapViewport(width, height, target, center, scale)
        }
    }
}
