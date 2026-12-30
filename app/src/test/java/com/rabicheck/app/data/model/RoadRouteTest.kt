package com.rabicheck.app.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoadRouteTest {
    private val start = ClinicPoint(16.0, 120.0)
    private val corner = ClinicPoint(16.0, 120.02)
    private val end = ClinicPoint(16.01, 120.02)
    private val route = RoadRoute(listOf(start, corner, corner, end), 3250.0, 350.0)

    @Test
    fun straightLineDistanceAccountsForLatitude() {
        assertEquals(0.0, distanceMeters(start, start), 0.01)
        assertEquals(2137.8, distanceMeters(start, corner), 1.0)
        assertEquals(1112.0, distanceMeters(end, corner), 1.0)
    }

    @Test
    fun checksTheRoadBetweenPointsAndAroundTurns() {
        assertFalse(route.isOffRoute(ClinicPoint(16.0005, 120.01), 5.0))
        assertFalse(route.isOffRoute(ClinicPoint(16.005, 120.02), 5.0))
        assertFalse(route.isOffRoute(corner, 5.0))
        assertTrue(route.isOffRoute(ClinicPoint(16.005, 120.01), 5.0))
    }

    @Test
    fun passingEitherEndCountsAsLeavingTheRoad() {
        assertTrue(route.isOffRoute(ClinicPoint(16.0, 119.999), 5.0))
        assertTrue(route.isOffRoute(ClinicPoint(16.011, 120.02), 5.0))
    }

    @Test
    fun ignoresSmallChangesAndUncertainLocations() {
        val nearby = ClinicPoint(16.00065, 120.01)
        val farther = ClinicPoint(16.0008, 120.01)
        assertFalse(route.isOffRoute(nearby, 3.0))
        assertTrue(route.isOffRoute(farther, 3.0))
        assertFalse(route.isOffRoute(farther, 50.0))
        assertFalse(route.isOffRoute(farther, Double.NaN))
        assertFalse(route.isOffRoute(farther, -1.0))
    }
}
