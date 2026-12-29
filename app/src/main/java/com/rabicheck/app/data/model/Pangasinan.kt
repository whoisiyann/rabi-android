package com.rabicheck.app.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object Pangasinan {
    val rings: List<List<ClinicPoint>> = loadOutlines()
    val west = rings.minOf { ring -> ring.minOf { point -> point.longitude } }
    val east = rings.maxOf { ring -> ring.maxOf { point -> point.longitude } }
    val north = rings.maxOf { ring -> ring.maxOf { point -> point.latitude } }
    val south = rings.minOf { ring -> ring.minOf { point -> point.latitude } }

    // Load Pangasinan boundaries
    private fun loadOutlines(): List<List<ClinicPoint>> {
        val mapFile = checkNotNull(javaClass.getResourceAsStream("/pangasinan.geojson"))
        return mapFile.bufferedReader().use { reader ->
            val text = reader.readText()
            val shape = Json.parseToJsonElement(text).jsonObject
            val polygons = shape.getValue("coordinates").jsonArray
            polygons.map { polygon -> readOutline(polygon.jsonArray) }
        }
    }

    // Read island coordinates
    private fun readOutline(polygon: JsonArray): List<ClinicPoint> {
        // One outline per island
        val outline = polygon.single().jsonArray
        return outline.map { vertex ->
            val coordinates = vertex.jsonArray
            val latitude = coordinates[1].jsonPrimitive.double
            val longitude = coordinates[0].jsonPrimitive.double
            ClinicPoint(latitude, longitude)
        }
    }

    // Keep focus in Pangasinan
    fun focus(point: ClinicPoint): ClinicPoint {
        if (contains(point)) return point

        var nearestDistanceSquared = Double.POSITIVE_INFINITY
        var nearest = point
        // Adjust longitude for Pangasinan
        val longitudeScaleAt16N = 0.961

        for (ring in rings) {
            for (index in 1 until ring.size) {
                val start = ring[index - 1]
                val end = ring[index]
                val edgeX = (end.longitude - start.longitude) * longitudeScaleAt16N
                val edgeY = end.latitude - start.latitude
                val lengthSquared = edgeX * edgeX + edgeY * edgeY
                if (lengthSquared == 0.0) continue

                // Find nearest edge point
                val pointX = (point.longitude - start.longitude) * longitudeScaleAt16N
                val pointY = point.latitude - start.latitude
                val projection = pointX * edgeX + pointY * edgeY
                val fraction = (projection / lengthSquared).coerceIn(0.0, 1.0)

                val gapX = pointX - fraction * edgeX
                val gapY = pointY - fraction * edgeY
                val distanceSquared = gapX * gapX + gapY * gapY
                if (distanceSquared < nearestDistanceSquared) {
                    nearestDistanceSquared = distanceSquared
                    val latitude = start.latitude + fraction * edgeY
                    val longitude = start.longitude + fraction * edgeX / longitudeScaleAt16N
                    nearest = ClinicPoint(latitude, longitude)
                }
            }
        }
        return nearest
    }

    // Check location in Pangasinan
    fun contains(point: ClinicPoint): Boolean {
        val longitude = point.longitude
        val latitude = point.latitude
        if (longitude !in west..east || latitude !in south..north) return false

        for (ring in rings) {
            var inside = false
            for (index in 1 until ring.size) {
                val start = ring[index - 1]
                val end = ring[index]

                // Include boundary points
                if (start.latitude == latitude && start.longitude == longitude) return true
                if (start.latitude == latitude && end.latitude == latitude) {
                    val left = minOf(start.longitude, end.longitude)
                    val right = maxOf(start.longitude, end.longitude)
                    if (longitude in left..right) return true
                }

                // Count horizontal crossings
                val startAbove = start.latitude > latitude
                val endAbove = end.latitude > latitude
                if (startAbove == endAbove) continue

                val width = end.longitude - start.longitude
                val height = end.latitude - start.latitude
                val crossing = start.longitude + width * (latitude - start.latitude) / height
                if (kotlin.math.abs(crossing - longitude) < 1e-10) return true
                if (crossing > longitude) inside = !inside
            }
            if (inside) return true
        }
        return false
    }
}
