package com.rabicheck.app.ui.centers

import com.rabicheck.app.data.model.Pangasinan

internal const val OSM_COPYRIGHT = "https://www.openstreetmap.org/copyright"

// The exterior is a solid polygon with a hole for each land mass. MapLibre projects
// the outline and the mask with the street tiles, including during a gesture.
private val exterior by lazy {
    val holes = Pangasinan.rings.joinToString { ring ->
        ring.asReversed().joinToString(prefix = "[", postfix = "]") { "[${it.longitude},${it.latitude}]" }
    }
    """{"type":"Polygon","coordinates":[[[80,-20],[160,-20],[160,55],[80,55],[80,-20]],$holes]}"""
}

// A local style avoids additional service dependencies. Only the displayed raster tiles are remote.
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
