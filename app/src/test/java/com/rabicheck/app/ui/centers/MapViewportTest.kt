package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.ClinicPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewportTest {
    private val west = ClinicPoint(16.42, 119.78)
    private val east = ClinicPoint(15.65, 120.97)

    @Test fun projectedGroupsSeparateOnZoomButCoincidentPinsStaySelectable() {
        val pins = linkedMapOf("a" to west, "b" to west, "c" to east)
        fun groups(gap: Int) = groupPins(pins, 48) { point ->
            (if (point == west) 100 else 100 + gap) to 60
        }.map { it.ids }
        assertEquals(listOf(listOf("a", "b", "c")), groups(47))
        assertEquals(listOf(listOf("a", "b"), listOf("c")), groups(48))
    }

    @Test fun wideSpreadFitsEvenOnSmallScreensWithNorthUp() {
        for ((w, h) in listOf(320 to 336, 720 to 324, 402 to 418)) {
            val map = MapViewport.fit(listOf(west, east), w, h, 48)
            assertTrue(map.x(west.longitude) in 24..w - 24)
            assertTrue(map.y(west.latitude) in 24..h - 24)
            assertTrue(map.x(east.longitude) in 24..w - 24)
            assertTrue(map.y(east.latitude) in 24..h - 24)
            assertTrue(map.x(west.longitude) < map.x(east.longitude))
            assertTrue(map.y(west.latitude) < map.y(east.latitude))
        }
    }

    @Test fun emptyMapShowsTheGulfAndOnePointCenters() {
        val empty = MapViewport.fit(emptyList(), 402, 418, 48)
        assertTrue(empty.x(120.3) in 135..265)
        assertTrue(empty.y(16.1) in 0..200)
        val single = MapViewport.fit(listOf(east), 320, 336, 48)
        assertEquals(160, single.x(east.longitude))
        assertEquals(168, single.y(east.latitude))
    }

    @Test fun groupsKeepEachIdOnceIncludingIdenticalAndNearbyLocations() {
        val pins = linkedMapOf("1" to west, "2" to west, "3" to west.copy(latitude = 16.421), "4" to east)
        val map = MapViewport.fit(pins.values, 402, 418, 48)
        assertEquals(listOf(listOf("1", "2", "3"), listOf("4")), map.groups(pins).map { it.ids })
    }
}
