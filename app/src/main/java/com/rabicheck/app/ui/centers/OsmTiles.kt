package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.Pangasinan

internal const val OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright"

// Hide areas outside Pangasinan
// Move outline with map
private val exterior by lazy {
    val holes = Pangasinan.rings.joinToString { ring ->
        val reversed = ring.asReversed()
        reversed.joinToString(prefix = "[", postfix = "]") { point ->
            "[${point.longitude},${point.latitude}]"
        }
    }
    """{"type":"Polygon","coordinates":[[[80,-20],[160,-20],[160,55],[80,55],[80,-20]],$holes]}"""
}

// Apply the bundled province boundary
internal fun osmStyle(template: String): String = template.replace("\"PROVINCE_MASK\"", exterior)

// Wait for first tile
internal class TileReadiness {
    private var received = false
    private var shown = false

    // Mark tile received
    fun tileReady() {
        received = true
    }

    // Check map readiness
    fun frame(fullyRendered: Boolean): Boolean {
        if (!fullyRendered || !received || shown) return false
        shown = true
        return true
    }
}
