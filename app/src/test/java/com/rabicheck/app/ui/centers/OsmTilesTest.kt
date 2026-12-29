package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.Pangasinan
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
            val source = style.getValue("sources").jsonObject.getValue("osm").jsonObject
            assertEquals("raster", source.getValue("type").jsonPrimitive.content)
            assertEquals("256", source.getValue("tileSize").jsonPrimitive.content)
            assertEquals("https://tile.openstreetmap.org/{z}/{x}/{y}.png",
                source.getValue("tiles").jsonArray.single().jsonPrimitive.content)
            assertTrue(source.getValue("attribution").jsonPrimitive.content.contains("OpenStreetMap"))
            return style.getValue("layers").jsonArray.first { it.jsonObject["source"]?.jsonPrimitive?.content == "osm" }
                .jsonObject.getValue("paint").toString()
        }
        assertNotEquals(paint(false), paint(true))
    }

    @Test fun opaqueExteriorAndOutlineCoverTheStreetsInBothThemes() {
        for (dark in listOf(false, true)) {
            val style = Json.parseToJsonElement(osmStyle(dark)).jsonObject
            val layers = style.getValue("layers").jsonArray.map { it.jsonObject }
            assertEquals(listOf("streets", "outside", "outline"),
                layers.takeLast(3).map { it.getValue("id").jsonPrimitive.content })
            val fill = layers[layers.lastIndex - 1]
            assertEquals("fill", fill.getValue("type").jsonPrimitive.content)
            assertEquals("line", layers.last().getValue("type").jsonPrimitive.content)
            val source = style.getValue("sources").jsonObject.getValue("exterior").jsonObject
            val paths = source.getValue("data").jsonObject.getValue("coordinates").jsonArray
            assertEquals(Pangasinan.rings.size + 1, paths.size)
            assertTrue(paths.all { it.jsonArray.first() == it.jsonArray.last() })
        }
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
