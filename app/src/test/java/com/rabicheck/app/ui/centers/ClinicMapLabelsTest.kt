package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.ClinicPoint
import org.junit.Assert.*
import org.junit.Test

class ClinicMapLabelsTest {
    @Test fun headingTurnsAcrossNorthWithoutSpinning() {
        assertEquals(350f, smoothHeading(null, -10f), 0.01f)
        assertEquals(359.56f, smoothHeading(359f, 1f), 0.01f)
        assertEquals(0.44f, smoothHeading(1f, 359f), 0.01f)
    }

    @Test fun labelsStayInsideAndAvoidPinsAndOtherNames() {
        val area = LabelBox(8, 90, 304, 420)
        val markers = listOf(LabelBox(15, 184, 48, 48), LabelBox(240, 190, 48, 48))
        val first = requireNotNull(placeLabel(markers[0], 140, 44, area, markers, 4))
        val second = requireNotNull(placeLabel(markers[1], 140, 44, area, markers + first, 4))
        assertFalse(first.intersects(second, 4))
        for (box in listOf(first, second)) {
            assertTrue(box.x >= area.x && box.right <= area.right)
            assertTrue(box.y >= area.y && box.bottom <= area.bottom)
            assertTrue(markers.none { it.intersects(box, 4) })
        }
        assertNull(placeLabel(markers[0], 140, 44, area, listOf(area), 4))
    }

    @Test fun overviewFitsBetweenHeaderAndSelectedCard() {
        val map = MapViewport.province(402, 874, 48, top = 136, bottom = 485)
        val province = com.rabicheck.app.data.model.Pangasinan
        assertTrue(map.y(province.north) >= 160)
        assertTrue(map.y(province.south) <= 461)
        assertEquals(16.04, map.latitude(map.y(16.04).toFloat()), 0.005)
    }

    @Test fun selectedClinicOwnsTheGroupPosition() {
        val sites = mapOf("A" to ClinicPoint(16.04, 120.34), "B" to ClinicPoint(16.05, 120.34))
        val group = groupPins(sites, 48, 320, 600, "B") {
            if (it == sites["A"]) 140 to 300 else 155 to 290
        }.single()
        assertEquals(listOf("B", "A"), group.ids)
        assertEquals(155, group.x)
        assertEquals(290, group.y)
        assertEquals(44, markerAnchor(group, "B", 48))
        assertEquals(24, markerAnchor(group, null, 48))
    }
}
