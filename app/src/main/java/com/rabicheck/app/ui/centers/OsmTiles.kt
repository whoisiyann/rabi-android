package com.rabicheck.app.ui.centers

internal const val OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright"

// A local style avoids additional service dependencies. Only the displayed raster tiles are remote.
internal fun osmStyle(dark: Boolean): String {
    val paint = if (dark) """
        "raster-brightness-min": 0.96, "raster-brightness-max": 0.09,
        "raster-hue-rotate": 180, "raster-saturation": -0.35
    """ else """"raster-saturation": -0.15"""
    return """
        {
          "version": 8,
          "sources": {
            "osm": {
              "type": "raster", "tileSize": 256, "maxzoom": 19,
              "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
              "attribution": "<a href='$OSM_COPYRIGHT'>© OpenStreetMap contributors</a>"
            }
          },
          "layers": [{
            "id": "streets", "type": "raster", "source": "osm",
            "paint": { "raster-fade-duration": 0, $paint }
          }]
        }
    """.trimIndent()
}

// A blank style can report a fully rendered frame before the first tile arrives.
internal class TileReadiness {
    private var received = false
    private var shown = false

    fun tileReady() { received = true }

    fun frame(fullyRendered: Boolean): Boolean {
        if (!fullyRendered || !received || shown) return false
        shown = true
        return true
    }
}
