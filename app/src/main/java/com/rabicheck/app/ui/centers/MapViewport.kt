package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import kotlin.math.abs
import kotlin.math.roundToInt

// Check province zoom
internal fun isProvinceOverview(zoom: Double, minimum: Double) = zoom <= minimum + 0.001

internal data class PinGroup(val x: Int, val y: Int, val ids: MutableList<String>)

// Center circular markers on coordinates
internal fun markerAnchor(group: PinGroup, selected: String?, target: Int): Int =
    if (selected in group.ids) target * 44 / 48 else target / 2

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
    selected: String? = null,
    project: (ClinicPoint) -> Pair<Int, Int>,
): List<PinGroup> {
    val groups = mutableListOf<PinGroup>()
    val ordered = if (selected in pins) pins.entries.sortedByDescending { it.key == selected } else pins.entries
    for ((id, point) in ordered) {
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
    private val centerY: Double = height / 2.0,
) {
    // Get horizontal position
    fun x(longitude: Double): Int {
        val offset = (longitude - center.longitude) * scale * ASPECT
        return (width / 2.0 + offset).roundToInt()
    }

    // Get vertical position
    fun y(latitude: Double): Int {
        val offset = (latitude - center.latitude) * scale
        return (centerY - offset).roundToInt()
    }

    // Get map latitude
    fun latitude(y: Float) = center.latitude - (y - centerY) / scale

    // Group clinic pins
    fun groups(pins: Map<String, ClinicPoint>, selected: String? = null) = groupPins(pins, target, width, height, selected) { point ->
        x(point.longitude) to y(point.latitude)
    }

    companion object {
        private const val ASPECT = 0.961

        // Fit route above the card
        fun route(width: Int, height: Int, target: Int, points: List<ClinicPoint>): MapViewport {
            val west = points.minOf { it.longitude }
            val east = points.maxOf { it.longitude }
            val south = points.minOf { it.latitude }
            val north = points.maxOf { it.latitude }
            val center = ClinicPoint((north + south) / 2, (east + west) / 2)
            val dx = (east - west).coerceAtLeast(0.004) * ASPECT
            val dy = (north - south).coerceAtLeast(0.004)
            val scale = minOf(maxOf(width - 2 * target, width / 3) / dx,
                maxOf(height - 5 * target, height / 4) / dy)
            return MapViewport(width, height, target, center, scale)
        }

        // Fit province within map
        fun province(width: Int, height: Int, target: Int, top: Int = 0, bottom: Int = height): MapViewport = with(Pangasinan) {
            val center = ClinicPoint((north + south) / 2, (east + west) / 2)
            val horizontalScale = (width - target).coerceAtLeast(1) / ((east - west) * ASPECT)
            val verticalScale = (bottom - top - target).coerceAtLeast(1) / (north - south)
            val scale = minOf(horizontalScale, verticalScale)
            MapViewport(width, height, target, center, scale, (top + bottom) / 2.0)
        }
    }
}
