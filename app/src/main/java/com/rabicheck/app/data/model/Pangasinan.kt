package com.rabicheck.app.data.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

// The packaged MultiPolygon has one exterior per island and no interior rings.
internal object Pangasinan {
    val rings: List<List<ClinicPoint>> = checkNotNull(
        javaClass.getResourceAsStream("/pangasinan.geojson"),
    ).bufferedReader().use { file ->
        val shape = Json.parseToJsonElement(file.readText()).jsonObject
        shape.getValue("coordinates").jsonArray.map { polygon ->
            polygon.jsonArray.single().jsonArray.map { vertex ->
                val xy = vertex.jsonArray
                ClinicPoint(xy[1].jsonPrimitive.double, xy[0].jsonPrimitive.double)
            }
        }
    }
    val west = rings.minOf { ring -> ring.minOf { it.longitude } }
    val east = rings.maxOf { ring -> ring.maxOf { it.longitude } }
    val north = rings.maxOf { ring -> ring.maxOf { it.latitude } }
    val south = rings.minOf { ring -> ring.minOf { it.latitude } }

    fun contains(point: ClinicPoint): Boolean {
        val x = point.longitude
        val y = point.latitude
        if (x !in west..east || y !in south..north) return false
        return rings.any { ring ->
            // Count horizontal ray crossings, including a point exactly on the boundary.
            var inside = false
            for (i in 1 until ring.size) {
                val a = ring[i - 1]
                val b = ring[i]
                if (a.latitude == y && b.latitude == y &&
                    x in minOf(a.longitude, b.longitude)..maxOf(a.longitude, b.longitude)) return true
                if ((a.latitude > y) == (b.latitude > y)) continue
                val cut = a.longitude + (b.longitude - a.longitude) * (y - a.latitude) / (b.latitude - a.latitude)
                if (cut == x) return true
                if (cut > x) inside = !inside
            }
            inside
        }
    }
}
