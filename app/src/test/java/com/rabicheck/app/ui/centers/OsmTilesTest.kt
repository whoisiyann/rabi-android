package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.Pangasinan
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class OsmTilesTest {
    private fun style(dark: Boolean): String {
        val name = if (dark) "dark" else "light"
        return osmStyle(java.io.File("src/main/assets/style_$name.json").readText())
    }

    @Test fun dayAndNightUseVectorStreetsWithoutRasterLayers() {
        for (dark in listOf(false, true)) {
            val style = Json.parseToJsonElement(style(dark)).jsonObject
            val source = style.getValue("sources").jsonObject.getValue("osm").jsonObject
            assertEquals("vector", source.getValue("type").jsonPrimitive.content)
            assertEquals("https://tiles.openfreemap.org/planet", source.getValue("url").jsonPrimitive.content)
            val layers = style.getValue("layers").jsonArray
            assertFalse(layers.any { it.jsonObject["type"]?.jsonPrimitive?.content == "raster" })
            val colors = if (dark) listOf("#1C1C1E", "#15283C", "#1E2E24", "#323236")
                else listOf("#F6F5F0", "#AADAFF", "#CBEBB6", "#FFFFFF")
            colors.forEach { assertTrue(layers.toString().contains(it)) }
        }
    }

    @Test fun opaqueExteriorAndOutlineCoverTheStreetsInBothThemes() {
        for (dark in listOf(false, true)) {
            val style = Json.parseToJsonElement(style(dark)).jsonObject
            val layers = style.getValue("layers").jsonArray.map { it.jsonObject }
            assertEquals(listOf("towns", "outside", "outline"),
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
