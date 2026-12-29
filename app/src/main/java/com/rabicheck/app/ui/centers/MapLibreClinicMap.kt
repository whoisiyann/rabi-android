package com.rabicheck.app.ui.centers

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.core.net.toUri
import androidx.core.view.doOnLayout
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.tile.TileOperation

private val provinceBounds by lazy {
    with(Pangasinan) { LatLngBounds.from(north, east, south, west) }
}

// Configure street map
internal fun clinicMapOptions(context: Context): MapLibreMapOptions {
    val options = MapLibreMapOptions.createFromAttributes(context)
    val camera = CameraPosition.Builder()
        .target(provinceBounds.center)
        .zoom(8.0)
        .build()
    return options.camera(camera)
        .textureMode(true)
        .setPrefetchZoomDelta(0)
        .maxZoomPreference(18.0)
        .logoEnabled(false)
        .attributionEnabled(false) // Show credit separately
        .compassEnabled(false)
        .rotateGesturesEnabled(false)
        .tiltGesturesEnabled(false)
        .scrollGesturesEnabled(true)
        .zoomGesturesEnabled(true)
}

// Convert map coordinates
private fun ClinicPoint.position() = LatLng(latitude, longitude)

internal class MapLibreClinicMap(
    private val view: ViewCenterMapBinding,
    private val state: StateFlow<CenterListState>,
) : StreetMap {
    private val context = view.root.context
    private val target = (48 * context.resources.displayMetrics.density).roundToInt()
    private val surface = MapView(context, clinicMapOptions(context))
    private val overlay = object : FrameLayout(context) {
        init { layoutDirection = View.LAYOUT_DIRECTION_LTR }

        // Draw province overview
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            view.clinicMap.drawOverview(canvas)
        }
    }
    private val scope = MainScope()
    private var clinics = emptyMap<String, Center>()
    private var selected: String? = null
    private lateinit var overview: CameraPosition
    private var closed = false
    private var resumed = false
    private var started = false
    private var created = false

    // Load street map
    override fun load(onLoaded: () -> Unit, onError: () -> Unit) {
        // Report errors after callbacks
        fun fail() {
            surface.post {
                if (!closed) onError()
            }
        }

        // Handle map errors
        fun guarded(action: () -> Unit) {
            if (closed) return
            try {
                action()
            } catch (_: RuntimeException) {
                fail()
            } catch (_: LinkageError) {
                fail()
            }
        }
        // Set up map controls
        fun configureMap(map: MapLibreMap) {
            map.setLatLngBoundsForCameraTarget(provinceBounds)
            fitProvince(map)
            surface.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                val widthChanged = right - left != oldRight - oldLeft
                val heightChanged = bottom - top != oldBottom - oldTop
                if (widthChanged || heightChanged) {
                    guarded { fitProvince(map) }
                }
            }
            view.mapRecenter.setOnClickListener {
                guarded {
                    val camera = CameraUpdateFactory.newCameraPosition(overview)
                    map.animateCamera(camera, 300)
                }
            }
            map.addOnCameraMoveStartedListener { overlay.visibility = View.INVISIBLE }
            map.addOnCameraIdleListener { guarded { settle(map) } }
            scope.launch {
                state.collect { current ->
                    guarded { render(map, current.pins, current.selectedId) }
                }
            }
            val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val dark = mode == Configuration.UI_MODE_NIGHT_YES
            val style = Style.Builder().fromJson(osmStyle(dark))
            map.setStyle(style) { guarded { drawPins(map) } }
        }

        guarded {
            view.streetMap.addView(surface, 0)
            view.streetMap.addView(overlay, 1)
            view.osmCredit.setOnClickListener {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, OSM_COPYRIGHT.toUri()))
                } catch (_: ActivityNotFoundException) {
                    // Keep credit visible
                }
            }
            val ready = TileReadiness()
            surface.addOnDidFailLoadingMapListener { fail() }
            surface.addOnRenderErrorListener { fail() }
            surface.addOnTileActionListener { action, _, _, _, _, _, source ->
                if (source != "osm") return@addOnTileActionListener
                when (action) {
                    TileOperation.LoadFromNetwork, TileOperation.LoadFromCache, TileOperation.EndParse -> ready.tileReady()
                    TileOperation.Error -> fail()
                    else -> Unit
                }
            }
            surface.addOnDidFinishRenderingFrameListener { fully, _, _ ->
                if (ready.frame(fully)) {
                    surface.post {
                        if (!closed) onLoaded()
                    }
                }
            }
            surface.onCreate(null)
            created = true
            surface.onStart()
            started = true
            surface.onResume()
            resumed = true
            surface.getMapAsync { map ->
                surface.doOnLayout {
                    guarded { configureMap(map) }
                }
            }
        }
    }

    // Fit entire province
    private fun fitProvince(map: MapLibreMap) {
        // Reset minimum zoom
        map.setMinZoomPreference(0.0)
        val inset = minOf(target / 2, surface.height / 4, surface.width / 4)
        val padding = IntArray(4) { inset }
        overview = checkNotNull(map.getCameraForLatLngBounds(provinceBounds, padding))
        map.setMinZoomPreference(overview.zoom)
        map.moveCamera(CameraUpdateFactory.newCameraPosition(overview))
    }

    // Adjust map position
    private fun settle(map: MapLibreMap) {
        val camera = map.cameraPosition
        val center = checkNotNull(camera.target)
        val limit = if (isProvinceOverview(camera.zoom, overview.zoom)) {
            checkNotNull(overview.target)
        } else {
            val focus = ClinicPoint(center.latitude, center.longitude)
            Pangasinan.focus(focus).position()
        }
        // Ignore tiny rounding differences
        if (abs(center.latitude - limit.latitude) > 0.000001 ||
            abs(center.longitude - limit.longitude) > 0.000001) {
            map.moveCamera(CameraUpdateFactory.newLatLng(limit))
        }
        drawPins(map)
    }

    // Update visible clinics
    private fun render(map: MapLibreMap, pins: List<Center>, selectedId: String?) {
        val next = pins.associateBy { it.id }
        if (next == clinics && selectedId == selected) return
        clinics = next
        selected = selectedId
        drawPins(map)
    }

    // Draw clinic pins
    private fun drawPins(map: MapLibreMap) {
        val projection = map.projection
        val points = clinics.mapValues { entry -> checkNotNull(entry.value.point) }
        val groups = groupPins(points, target, surface.width, surface.height) { point ->
            val pixel = projection.toScreenLocation(point.position())
            pixel.x.roundToInt() to pixel.y.roundToInt()
        }
        overlay.setWillNotDraw(!isProvinceOverview(map.cameraPosition.zoom, overview.zoom))
        overlay.invalidate()
        overlay.removeAllViews()
        for (group in groups) {
            view.clinicMap.addPin(overlay, group, clinics, selected)
        }
        overlay.visibility = View.VISIBLE
    }

    // Release map resources
    override fun close() {
        closed = true
        scope.cancel()
        view.mapRecenter.setOnClickListener(null)
        view.osmCredit.setOnClickListener(null)
        view.streetMap.removeView(overlay)
        view.streetMap.removeView(surface)
        releaseMap(
            { if (resumed) surface.onPause() },
            { if (started) surface.onStop() },
            { if (created) surface.onDestroy() },
        )
    }
}
