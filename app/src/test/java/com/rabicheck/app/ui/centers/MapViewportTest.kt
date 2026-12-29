package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewportTest {
    private val west = ClinicPoint(16.398, 119.943)
    private val east = ClinicPoint(16.02, 120.74)

    @Test fun overviewUsesCrispRegionalLabelsOnlyAtTheZoomFloor() {
        assertTrue(isProvinceOverview(7.48, 7.48))
        assertTrue(isProvinceOverview(7.48000001, 7.48))
        assertTrue(!isProvinceOverview(7.50, 7.48))
        assertTrue(!isProvinceOverview(13.0, 7.48))
    }

    @Test fun focusStaysInsideTheOutlineEvenAtAnEmptyCorner() {
        val town = ClinicPoint(16.04, 120.34)
        assertEquals(town, Pangasinan.focus(town))
        val edge = Pangasinan.focus(ClinicPoint(Pangasinan.north, Pangasinan.east))
        assertTrue(Pangasinan.contains(edge))
        assertTrue(edge.longitude > 120.45)
    }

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
            val map = MapViewport.province(w, h, 48)
            assertTrue(map.x(west.longitude) in 24..w - 24)
            assertTrue(map.y(west.latitude) in 24..h - 24)
            assertTrue(map.x(east.longitude) in 24..w - 24)
            assertTrue(map.y(east.latitude) in 24..h - 24)
            assertTrue(map.x(west.longitude) < map.x(east.longitude))
            assertTrue(map.y(west.latitude) < map.y(east.latitude))
        }
    }

    @Test fun emptyAndFilteredMapsKeepTheWholeProvinceInView() {
        for ((w, h) in listOf(402 to 418, 320 to 180, 720 to 240)) {
            val map = MapViewport.province(w, h, 48)
            val clinic = mapOf("only" to ClinicPoint(16.04, 120.34))
            assertTrue(map.groups(emptyMap()).isEmpty())
            assertEquals(listOf("only"), map.groups(clinic).single().ids)
            assertTrue(map.x(Pangasinan.west) >= 24)
            assertTrue(map.x(Pangasinan.east) <= w - 24)
            assertTrue(map.y(Pangasinan.north) >= 24)
            assertTrue(map.y(Pangasinan.south) <= h - 24)
        }
    }

    @Test fun groupsKeepEachIdOnceIncludingIdenticalAndNearbyLocations() {
        val pins = linkedMapOf("1" to west, "2" to west, "3" to west.copy(latitude = 16.421), "4" to east)
        val map = MapViewport.province(402, 418, 48)
        assertEquals(listOf(listOf("1", "2", "3"), listOf("4")), map.groups(pins).map { it.ids })
    }

    @Test fun visiblePinsCannotBeHiddenByAnOffscreenGroupAnchor() {
        for ((outer, inner) in listOf(
            (-30 to 60) to (10 to 60), (149 to 60) to (109 to 60),
            (60 to -30) to (60 to 10), (60 to 149) to (60 to 109),
        )) {
            val points = linkedMapOf("outside" to west, "inside" to east)
            for (order in listOf(points, points.toList().reversed().toMap())) {
                val groups = groupPins(order, 48, 120, 120) { if (it == west) outer else inner }
                assertEquals(listOf("inside"), groups.single().ids)
                assertEquals(inner, groups.single().x to groups.single().y)
            }
        }
    }

    @Test fun shortViewportLeavesRoomToDragAndAvoidsTheDock() {
        assertEquals(418, streetMapHeight(418, 760, 229, 48))
        assertEquals(301, streetMapHeight(418, 530, 229, 48))
        assertTrue(streetMapHeight(420, 230, 210, 48) in 120..182)
    }
}
