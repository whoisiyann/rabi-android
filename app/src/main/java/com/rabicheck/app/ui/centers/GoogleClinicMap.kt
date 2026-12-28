package com.rabicheck.app.ui.centers

import android.content.Context
import android.content.res.Configuration
import android.view.View.MeasureSpec
import androidx.core.view.doOnLayout
import androidx.core.view.drawToBitmap
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapColorScheme
import com.google.android.gms.maps.model.MarkerOptions
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
import kotlin.math.roundToInt
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private val gulf = LatLng(15.99, 120.31)

internal fun clinicMapOptions(context: Context): GoogleMapOptions {
    val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    return GoogleMapOptions()
        .camera(CameraPosition.fromLatLngZoom(gulf, 10f))
        .mapColorScheme(if (night == Configuration.UI_MODE_NIGHT_YES) MapColorScheme.DARK else MapColorScheme.LIGHT)
        .scrollGesturesEnabled(true)
        .zoomGesturesEnabled(true)
        .rotateGesturesEnabled(false)
        .tiltGesturesEnabled(false)
        .mapToolbarEnabled(false)
        .zoomControlsEnabled(false)
}

private fun ClinicPoint.position() = LatLng(latitude, longitude)

internal class GoogleClinicMap(
    private val view: ViewCenterMapBinding,
    private val state: StateFlow<CenterListState>,
) : StreetMap {
    private val context = view.root.context
    private val target = (48 * context.resources.displayMetrics.density).roundToInt()
    private val surface = MapView(context, clinicMapOptions(context))
    private val scope = MainScope()
    private val icons = mutableMapOf<Pair<Int, Boolean>, BitmapDescriptor>()
    private val choices = mutableMapOf<String, List<String>>()
    private var clinics = emptyMap<String, Center>()
    private var selected: String? = null
    private var closed = false
    private var resumed = false
    private var started = false
    private var created = false

    // A session is scoped to the resumed map screen and is disposed on pause or disconnect.
    override fun load(onLoaded: () -> Unit, onError: () -> Unit) {
        fun guarded(action: () -> Unit) {
            if (closed) return
            try {
                action()
            } catch (_: RuntimeException) {
                onError()
            }
        }
        guarded {
            view.streetMap.addView(surface)
            surface.onCreate(null)
            created = true
            surface.onStart()
            started = true
            surface.onResume()
            resumed = true
            surface.getMapAsync { map ->
                surface.doOnLayout {
                    guarded {
                        map.setOnMarkerClickListener { marker ->
                            guarded {
                                val matches = choices[marker.id].orEmpty().mapNotNull(clinics::get)
                                if (matches.isNotEmpty()) view.clinicMap.onChoose(matches)
                            }
                            true
                        }
                        map.setOnCameraIdleListener { guarded { drawPins(map) } }
                        scope.launch {
                            state.collect { current ->
                                guarded { render(map, current.pins, current.selectedId) }
                            }
                        }
                        map.setOnMapLoadedCallback { if (!closed) onLoaded() }
                    }
                }
            }
        }
    }

    private fun render(map: GoogleMap, pins: List<Center>, selectedId: String?) {
        val next = pins.associateBy { it.id }
        if (next == clinics && selectedId == selected) return
        val fit = next.size != clinics.size || next.any { (id, center) -> clinics[id]?.point != center.point }
        clinics = next
        selected = selectedId
        if (fit) {
            val locations = pins.map { checkNotNull(it.point).position() }.distinct()
            val camera = when (locations.size) {
                0 -> CameraUpdateFactory.newLatLngZoom(gulf, 10f)
                1 -> CameraUpdateFactory.newLatLngZoom(locations.single(), 13f)
                else -> {
                    val bounds = LatLngBounds.builder().apply { locations.forEach { include(it) } }.build()
                    CameraUpdateFactory.newLatLngBounds(bounds, minOf(target, surface.height / 3))
                }
            }
            map.moveCamera(camera)
        }
        drawPins(map)
    }

    private fun drawPins(map: GoogleMap) {
        val projection = map.projection
        val points = clinics.mapValues { checkNotNull(it.value.point) }
        val groups = groupPins(points, target, surface.width, surface.height) {
            val pixel = projection.toScreenLocation(it.position())
            pixel.x to pixel.y
        }
        map.clear()
        choices.clear()
        for (group in groups) {
            val items = group.ids.map(clinics::getValue)
            val active = selected in group.ids
            val pin = view.clinicMap.markerView(items, active)
            val icon = icons.getOrPut(items.size to active) {
                val exact = MeasureSpec.makeMeasureSpec(target, MeasureSpec.EXACTLY)
                pin.measure(exact, exact)
                pin.layout(0, 0, target, target)
                BitmapDescriptorFactory.fromBitmap(pin.drawToBitmap())
            }
            val marker = map.addMarker(
                MarkerOptions().position(checkNotNull(items.first().point).position())
                    .icon(icon).anchor(0.5f, 0.5f).contentDescription(pin.contentDescription.toString())
                    .zIndex(if (active) 1f else 0f),
            )
            if (marker != null) choices[marker.id] = group.ids
        }
    }

    override fun close() {
        closed = true
        scope.cancel()
        view.streetMap.removeView(surface)
        releaseMap(
            { if (resumed) surface.onPause() },
            { if (started) surface.onStop() },
            { if (created) surface.onDestroy() },
        )
    }
}
