package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.ClinicPoint
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class PinGroup(val x: Int, val y: Int, val ids: MutableList<String>)

// Reserve at least one touch target outside the map for dragging the parent list.
internal fun streetMapHeight(preferred: Int, available: Int, header: Int, target: Int): Int {
    val belowHeader = maxOf(available - header, 3 * target)
    return minOf(preferred, belowHeader, maxOf(target, available - target))
}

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
        val overlap = groups.find { abs(it.x - x) < target && abs(it.y - y) < target }
        if (overlap == null) groups += PinGroup(x, y, mutableListOf(id))
        else overlap.ids += id
    }
    return groups
}

// A local equirectangular overview. At 16°N one longitude degree is about 0.961 latitude degrees.
internal class MapViewport private constructor(
    private val width: Int,
    private val height: Int,
    private val target: Int,
    private val center: ClinicPoint,
    private val scale: Double,
) {
    fun x(longitude: Double) = (width / 2.0 + (longitude - center.longitude) * scale * ASPECT).roundToInt()
    fun y(latitude: Double) = (height / 2.0 - (latitude - center.latitude) * scale).roundToInt()

    fun groups(pins: Map<String, ClinicPoint>) = groupPins(pins, target) {
        x(it.longitude) to y(it.latitude)
    }

    companion object {
        private const val ASPECT = 0.961

        fun fit(points: Collection<ClinicPoint>, width: Int, height: Int, target: Int): MapViewport {
            val region = points.ifEmpty { listOf(ClinicPoint(15.99, 120.31)) }
            val west = region.minOf { it.longitude }
            val east = region.maxOf { it.longitude }
            val north = region.maxOf { it.latitude }
            val south = region.minOf { it.latitude }
            val center = ClinicPoint((north + south) / 2, (east + west) / 2)
            val scale = minOf(
                (width - target) / maxOf((east - west) * ASPECT, 0.245),
                (height - target) / maxOf(north - south, 0.245),
            )
            return MapViewport(width, height, target, center, scale)
        }
    }
}
