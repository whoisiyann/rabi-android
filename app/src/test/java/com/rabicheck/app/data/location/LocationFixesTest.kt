package com.rabicheck.app.data.location

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationFixesTest {
    private val fixes = LocationFixes()
    private val now = 20_000_000_000L

    @Test fun skipsStaleAndOutOfOrderLocations() {
        assertFalse(fixes.accept(now - 6_000_000_000L, now, 8f, true))
        assertTrue(fixes.accept(now - 250_000_000L, now, 8f, true))
        assertFalse(fixes.accept(now - 350_000_000L, now, 5f, true))
        assertTrue(fixes.accept(now, now, 6f, true))
        assertFalse(fixes.accept(now, now, 6f, true))
    }

    @Test fun recentGpsFixWinsOverNetworkDrift() {
        assertTrue(fixes.accept(now, now, 6f, true))
        val later = now + 500_000_000L
        assertFalse(fixes.accept(later, later, 85f, true))
        assertTrue(fixes.accept(later, later, 10f, true))
        val fallback = now + 4_000_000_000L
        assertTrue(fixes.accept(fallback, fallback, 85f, true))
    }

    @Test fun approximateAccessStillAllowsDistances() {
        assertFalse(fixes.accept(now, now, null, true))
        assertFalse(fixes.accept(now, now, 160f, true))
        assertTrue(fixes.accept(now, now, 500f, false))
    }
}
