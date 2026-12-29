package com.rabicheck.app.ui.centers

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class OsmTilesTest {
    @Test fun dayAndNightUseOneKeylessRasterSourceAndDifferentPaint() {
        fun paint(dark: Boolean): String {
            val style = Json.parseToJsonElement(osmStyle(dark)).jsonObject
            val source = style.getValue("sources").jsonObject.values.single().jsonObject
            assertEquals("raster", source.getValue("type").jsonPrimitive.content)
            assertEquals("256", source.getValue("tileSize").jsonPrimitive.content)
            assertEquals("https://tile.openstreetmap.org/{z}/{x}/{y}.png",
                source.getValue("tiles").jsonArray.single().jsonPrimitive.content)
            assertTrue(source.getValue("attribution").jsonPrimitive.content.contains("OpenStreetMap"))
            return style.getValue("layers").jsonArray.single().jsonObject.getValue("paint").toString()
        }
        assertNotEquals(paint(false), paint(true))
    }

    @Test fun emptyStyleAndIncompleteFramesDoNotReplaceTheRegionalMap() {
        val readiness = TileReadiness()
        assertFalse(readiness.frame(fullyRendered = true))
        readiness.tileReady()
        assertFalse(readiness.frame(fullyRendered = false))
        assertTrue(readiness.frame(fullyRendered = true))
        assertFalse(readiness.frame(fullyRendered = true))
    }
}
