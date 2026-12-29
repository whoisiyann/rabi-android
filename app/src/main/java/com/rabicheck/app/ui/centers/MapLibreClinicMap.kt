package com.rabicheck.app.ui.centers

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.widget.FrameLayout
import androidx.core.net.toUri
import androidx.core.view.doOnLayout
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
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

private val gulf = LatLng(15.99, 120.31)

internal fun clinicMapOptions(context: Context): MapLibreMapOptions =
    MapLibreMapOptions.createFromAttributes(context)
        .camera(CameraPosition.Builder().target(gulf).zoom(9.0).build())
        .textureMode(true)
        .setPrefetchZoomDelta(0)
        .maxZoomPreference(18.0)
        .logoEnabled(false)
        .attributionEnabled(false) // The accessible OSM credit is rendered above our pins.
        .compassEnabled(false)
        .rotateGesturesEnabled(false)
        .tiltGesturesEnabled(false)
        .scrollGesturesEnabled(true)
        .zoomGesturesEnabled(true)

private fun ClinicPoint.position() = LatLng(latitude, longitude)

internal class MapLibreClinicMap(
    private val view: ViewCenterMapBinding,
    private val state: StateFlow<CenterListState>,
) : StreetMap {
    private val context = view.root.context
    private val target = (48 * context.resources.displayMetrics.density).roundToInt()
    private val surface = MapView(context, clinicMapOptions(context))
    private val overlay = FrameLayout(context).apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
    private val scope = MainScope()
    private var clinics = emptyMap<String, Center>()
    private var selected: String? = null
    private var closed = false
    private var resumed = false
    private var started = false
    private var created = false

    override fun load(onLoaded: () -> Unit, onError: () -> Unit) {
        // Never destroy the native renderer inside one of its own callbacks.
        fun fail() { surface.post { if (!closed) onError() } }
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
        guarded {
            view.streetMap.addView(surface, 0)
            view.streetMap.addView(overlay, 1)
            view.osmCredit.setOnClickListener {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, OSM_COPYRIGHT.toUri()))
                } catch (_: ActivityNotFoundException) {
                    // The credit remains visible on devices without a browser.
                }
            }
            val ready = TileReadiness()
            surface.addOnDidFailLoadingMapListener { fail() }
            surface.addOnRenderErrorListener { fail() }
            surface.addOnTileActionListener { action, _, _, _, _, _, _ ->
                when (action) {
                    TileOperation.LoadFromNetwork, TileOperation.LoadFromCache, TileOperation.EndParse -> ready.tileReady()
                    TileOperation.Error -> fail()
                    else -> Unit
                }
            }
            surface.addOnDidFinishRenderingFrameListener { fully, _, _ ->
                if (ready.frame(fully)) surface.post { if (!closed) onLoaded() }
            }
            surface.onCreate(null)
            created = true
            surface.onStart()
            started = true
            surface.onResume()
            resumed = true
            surface.getMapAsync { map ->
                surface.doOnLayout {
                    guarded {
                        map.addOnCameraMoveStartedListener { overlay.visibility = View.INVISIBLE }
                        map.addOnCameraIdleListener { guarded { drawPins(map) } }
                        scope.launch {
                            state.collect { current ->
                                guarded { render(map, current.pins, current.selectedId) }
                            }
                        }
                        val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                        map.setStyle(Style.Builder().fromJson(osmStyle(mode == Configuration.UI_MODE_NIGHT_YES))) {
                            guarded { drawPins(map) }
                        }
                    }
                }
            }
        }
    }

    private fun render(map: MapLibreMap, pins: List<Center>, selectedId: String?) {
        val next = pins.associateBy { it.id }
        if (next == clinics && selectedId == selected) return
        val fit = next.size != clinics.size || next.any { (id, center) -> clinics[id]?.point != center.point }
        clinics = next
        selected = selectedId
        if (fit) {
            val locations = pins.map { checkNotNull(it.point).position() }.distinct()
            val camera = when (locations.size) {
                0 -> CameraUpdateFactory.newLatLngZoom(gulf, 9.0)
                1 -> CameraUpdateFactory.newLatLngZoom(locations.single(), 12.0)
                else -> {
                    val bounds = LatLngBounds.Builder().apply { locations.forEach { include(it) } }.build()
                    CameraUpdateFactory.newLatLngBounds(bounds, minOf(target, surface.height / 3))
                }
            }
            map.moveCamera(camera)
        }
        drawPins(map)
    }

    private fun drawPins(map: MapLibreMap) {
        val projection = map.projection
        val points = clinics.mapValues { checkNotNull(it.value.point) }
        val groups = groupPins(points, target, surface.width, surface.height) {
            val pixel = projection.toScreenLocation(it.position())
            pixel.x.roundToInt() to pixel.y.roundToInt()
        }
        overlay.removeAllViews()
        groups.forEach { view.clinicMap.addPin(overlay, it, clinics, selected) }
        overlay.visibility = View.VISIBLE
    }

    override fun close() {
        closed = true
        scope.cancel()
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
