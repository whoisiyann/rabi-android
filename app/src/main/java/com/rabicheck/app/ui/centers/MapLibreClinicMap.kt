package com.rabicheck.app.ui.centers

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.net.toUri
import androidx.core.view.doOnLayout
import androidx.core.view.doOnPreDraw
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import org.maplibre.android.gestures.MoveGestureDetector
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdate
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
    private val drawing = TripDrawing(context.resources.displayMetrics.density)
    private var lastFocus = -1
    private var lastTrip = state.value.trip
    private var lastNearest: String? = null
    private val overlay = object : FrameLayout(context) {
        init { layoutDirection = View.LAYOUT_DIRECTION_LTR }

        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var dragging = false

        // Pass marker drags to the map
        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                downX = event.x
                downY = event.y
                dragging = false
            } else if (!dragging && event.actionMasked == MotionEvent.ACTION_MOVE &&
                event.pointerCount == 1 && (abs(event.x - downX) > slop || abs(event.y - downY) > slop)) {
                dragging = true
                val start = MotionEvent.obtain(event)
                try {
                    start.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(start)
                    start.action = MotionEvent.ACTION_DOWN
                    start.setLocation(downX, downY)
                    surface.dispatchTouchEvent(start)
                } finally {
                    start.recycle()
                }
            }
            return if (dragging) surface.dispatchTouchEvent(event) else super.dispatchTouchEvent(event)
        }

        // Draw province overview
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            drawing.drawRoad(canvas)
            drawing.drawHeading(canvas, view.clinicMap.heading ?: lastTrip.course)
        }

        override fun dispatchDraw(canvas: Canvas) {
            super.dispatchDraw(canvas)
            drawing.drawPosition(canvas)
        }
    }
    private val scope = MainScope()
    private var clinics = emptyMap<String, Center>()
    private var selected: String? = null
    private val markers = mutableMapOf<List<String>, View>()
    private val labels = mutableMapOf<String, TextView>()
    private var highlight: String? = null
    private var manualPan = false
    private var renderPending = false
    private lateinit var overview: CameraPosition
    private var closed = false
    private var resumed = false
    private var started = false
    private var created = false
    private val ready = TileReadiness()
    private var failed = false

    // Load street map
    override fun load(onLoaded: () -> Unit, onError: () -> Unit) {
        // Report errors after callbacks
        fun fail() {
            surface.post {
                if (!closed && !failed) {
                    failed = true
                    onError()
                }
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
        // Read final panel and header bounds
        fun scheduleRender(map: MapLibreMap) {
            if (renderPending || closed) return
            renderPending = true
            surface.doOnPreDraw {
                renderPending = false
                guarded { render(map, state.value) }
            }
            surface.invalidate()
        }

        // Set up map controls
        fun configureMap(map: MapLibreMap) {
            map.setLatLngBoundsForCameraTarget(provinceBounds)
            fitProvince(map)
            surface.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
                val widthChanged = right - left != oldRight - oldLeft
                val heightChanged = bottom - top != oldBottom - oldTop
                if (widthChanged || heightChanged) {
                    guarded {
                        fitProvince(map)
                        lastFocus = -1
                        render(map, state.value)
                    }
                }
            }
            map.addOnCameraMoveListener { guarded { drawPins(map, moving = true) } }
            map.addOnCameraIdleListener { guarded { settle(map) } }
            map.addOnMoveListener(object : MapLibreMap.OnMoveListener {
                override fun onMoveBegin(detector: MoveGestureDetector) {
                    manualPan = true
                    view.clinicMap.onPan()
                }
                override fun onMove(detector: MoveGestureDetector) = Unit
                override fun onMoveEnd(detector: MoveGestureDetector) = Unit
            })
            val mode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
            val file = if (mode == Configuration.UI_MODE_NIGHT_YES) "style_dark.json" else "style_light.json"
            scope.launch {
                val json = try {
                    withContext(Dispatchers.IO) {
                        context.assets.open(file).bufferedReader().use { osmStyle(it.readText()) }
                    }
                } catch (_: java.io.IOException) {
                    fail()
                    return@launch
                }
                guarded {
                    map.setStyle(Style.Builder().fromJson(json)) { guarded { drawPins(map) } }
                }
                state.collect { scheduleRender(map) }
            }
        }

        // Reposition when the preview changes
        fun observeInsets(map: MapLibreMap) {
            val listener = View.OnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
                if (top == oldTop && bottom == oldBottom) return@OnLayoutChangeListener
                val screen = state.value
                if (!manualPan && (screen.selectedId != null || screen.focusUser)) lastFocus = -1
                scheduleRender(map)
            }
            view.mapBottom.addOnLayoutChangeListener(listener)
            view.mapTop.addOnLayoutChangeListener(listener)
            scope.coroutineContext[Job]?.invokeOnCompletion {
                view.mapBottom.removeOnLayoutChangeListener(listener)
                view.mapTop.removeOnLayoutChangeListener(listener)
            }
        }

        guarded {
            view.streetMap.addView(surface, 0)
            view.streetMap.addView(overlay, 1)
            view.clinicMap.onHeadingChanged = { overlay.postInvalidateOnAnimation() }
            view.osmCredit.setOnClickListener {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, OSM_COPYRIGHT.toUri()))
                } catch (_: ActivityNotFoundException) {
                    // Keep credit visible
                }
            }
            surface.addOnDidFailLoadingMapListener { fail() }
            surface.addOnRenderErrorListener { fail() }
            surface.addOnTileActionListener { action, _, _, _, _, _, source ->
                if (source != "osm") return@addOnTileActionListener
                when (action) {
                    TileOperation.LoadFromNetwork, TileOperation.LoadFromCache, TileOperation.EndParse -> ready.tileReady()
                    else -> Unit
                }
            }
            surface.addOnDidFinishRenderingFrameListener { fully, _, _ ->
                // Road labels may arrive later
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
                    guarded {
                        configureMap(map)
                        observeInsets(map)
                    }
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
    private fun render(map: MapLibreMap, screen: CenterListState) {
        val next = screen.pins.associateBy { it.id }
        val focusChanged = lastFocus != screen.focusChange || (next != clinics && !screen.focusUser)
        if (focusChanged) manualPan = false
        val trip = screen.trip
        val road = trip.road
        val newRoad = road != null && (road != lastTrip.road || lastFocus == -1)
        val moved = trip.position != lastTrip.position
        if (!focusChanged && next == clinics && screen.selectedId == selected &&
            trip == lastTrip && lastNearest == screen.nearestId) return

        if (selected != screen.selectedId || next != clinics || lastNearest != screen.nearestId) {
            if (selected != screen.selectedId) highlight = screen.selectedId
            overlay.removeAllViews()
            markers.clear()
            labels.clear()
        }
        val firstFix = lastTrip.position == null
        lastTrip = trip
        drawing.moveTo(trip.position) {
            drawing.projectDot { point -> map.projection.toScreenLocation(point.position()) }
            overlay.invalidate()
        }
        lastFocus = screen.focusChange
        lastNearest = screen.nearestId
        clinics = next
        selected = screen.selectedId
        val pin = clinics[selected]?.point
        val top = view.mapTop.bottom.coerceAtMost(surface.height / 3)
        val bottom = (surface.height - view.mapBottom.top - target).coerceIn(0, surface.height / 2)
        fun move(update: CameraUpdate, tracking: Boolean = false) {
            if (!view.streetMap.interactive || !ValueAnimator.areAnimatorsEnabled()) {
                map.moveCamera(update)
            } else if (tracking) {
                map.easeCamera(update, FIX_MILLIS.toInt(), false)
            } else {
                map.easeCamera(update, CAMERA_MILLIS)
            }
        }

        fun center(point: ClinicPoint, zoom: Double, tracking: Boolean = false) {
            val camera = CameraPosition.Builder()
                .target(point.position())
                .zoom(zoom)
                .padding(0.0, top.toDouble(), 0.0, bottom.toDouble())
                .build()
            move(CameraUpdateFactory.newCameraPosition(camera), tracking)
        }

        // Fit the whole driving route
        when {
            screen.focusUser && (focusChanged || moved) && trip.position != null -> {
                val tracking = !firstFix && !focusChanged
                val zoom = if (tracking) map.cameraPosition.zoom else if (trip.following) 16.0 else 15.0
                center(trip.position, zoom, tracking)
            }
            newRoad -> {
                val bounds = LatLngBounds.Builder()
                for (point in road.points) bounds.include(point.position())
                trip.position?.let { bounds.include(it.position()) }
                pin?.let { bounds.include(it.position()) }
                val inset = minOf(target, surface.width / 4)
                move(CameraUpdateFactory.newLatLngBounds(bounds.build(), inset, top, inset, bottom))
            }
            focusChanged && screen.overview -> move(CameraUpdateFactory.newCameraPosition(overview))
            focusChanged && pin != null -> {
                center(pin, 16.0)
            }
            focusChanged && !screen.focusUser -> {
                val places = clinics.values.filter { it.town == screen.mapTown }.mapNotNull { it.point }
                if (places.isNotEmpty() && places.distinct().size == 1) {
                    center(places.first(), 15.0)
                } else if (places.isNotEmpty()) {
                    val bounds = LatLngBounds.Builder()
                    places.forEach { bounds.include(it.position()) }
                    val vertical = minOf(target * 4, surface.height / 3)
                    move(CameraUpdateFactory.newLatLngBounds(bounds.build(), target, vertical, target, vertical))
                } else move(CameraUpdateFactory.newCameraPosition(overview))
            }
        }
        drawPins(map)
    }

    // Draw clinic pins
    private fun drawPins(map: MapLibreMap, moving: Boolean = false) {
        val projection = map.projection
        val points = clinics.mapValues { entry -> checkNotNull(entry.value.point) }
        val groups = groupPins(points, target, surface.width, surface.height, selected) { point ->
            val pixel = projection.toScreenLocation(point.position())
            pixel.x.roundToInt() to pixel.y.roundToInt()
        }
        drawing.project(state.value.trip) { point -> projection.toScreenLocation(point.position()) }
        overlay.setWillNotDraw(drawing.dot == null && state.value.trip.road == null)
        overlay.invalidate()
        // Translate existing views during camera motion
        val visible = groups.mapTo(mutableSetOf()) { it.ids }
        markers.keys.removeAll { ids ->
            if (ids in visible) false else {
                overlay.removeView(markers[ids])
                true
            }
        }
        for (group in groups) {
            val pin = markers.getOrPut(group.ids) {
                view.clinicMap.addPin(overlay, group, clinics, selected)
            }
            val params = pin.layoutParams as FrameLayout.LayoutParams
            pin.translationX = (group.x - target / 2 - params.leftMargin).toFloat()
            pin.translationY = (group.y - markerAnchor(group, selected, target) - params.topMargin).toFloat()
            if (highlight in group.ids) {
                pin.highlightClinic(target)
                highlight = null
            }
        }
        val screen = state.value
        val showLabels = (!moving || screen.focusUser) && !screen.overview && screen.trip.destination == null
        if (showLabels) view.labelPins(overlay, groups, clinics, selected, drawing.dot, target, labels)
        else labels.values.forEach { it.visibility = View.INVISIBLE }
        overlay.visibility = View.VISIBLE
    }

    // Release map resources
    override fun close() {
        closed = true
        drawing.stop()
        scope.cancel()
        view.clinicMap.onHeadingChanged = null
        view.streetMap.removeView(overlay)
        view.streetMap.removeView(surface)
        releaseMap(
            { if (resumed) surface.onPause() },
            { if (started) surface.onStop() },
            { if (created) surface.onDestroy() },
        )
    }
}
