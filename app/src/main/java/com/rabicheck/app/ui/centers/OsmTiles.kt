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

// Style map tiles locally
internal fun osmStyle(dark: Boolean): String {
    val water = if (dark) "#203F54" else "#CDE8F4"
    val edge = if (dark) "#E7C7A8" else "#885635"
    val paint = if (dark) """
        "raster-brightness-min": 1, "raster-brightness-max": 0.13,
        "raster-hue-rotate": 180, "raster-saturation": -0.35
    """ else """"raster-saturation": -0.15"""
    return """
        {
          "version": 8,
          "sources": {
            "osm": {
              "type": "raster", "tileSize": 256, "maxzoom": 19,
              "bounds": [${Pangasinan.west},${Pangasinan.south},${Pangasinan.east},${Pangasinan.north}],
              "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
              "attribution": "<a href='$OSM_COPYRIGHT'>© OpenStreetMap contributors</a>"
            },
            "exterior": {"type":"geojson", "data":$exterior, "tolerance":0.15}
          },
          "layers": [{
            "id": "streets", "type": "raster", "source": "osm",
            "paint": { "raster-fade-duration": 0, $paint }
          }, {
            "id": "outside", "type": "fill", "source": "exterior",
            "paint": {"fill-color": "$water", "fill-opacity": 1}
          }, {
            "id": "outline", "type": "line", "source": "exterior",
            "layout": {"line-join":"round"},
            "paint": {"line-color": "$edge", "line-width": 1.5}
          }]
        }
    """.trimIndent()
}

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
