package com.rabicheck.app.ui.centers

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.R
import com.rabicheck.app.data.location.canLocate
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.rabicheck.app.data.location.hasLocation
import com.rabicheck.app.data.location.watchPosition
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.centers.LocationStatus
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal class CenterLocation(
    private val screen: CenterListFragment,
    private val model: () -> CenterListViewModel,
) {
    private var prompt: AlertDialog? = null
    private var pendingFocus: Boolean? = null
    private var denied = false
    val awaitingSettings get() = pendingFocus != null

    private val permission = screen.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (!screen.isAdded || model().state.value.trip.status != LocationStatus.PERMISSION) return@registerForActivityResult
        denied = !screen.requireContext().hasLocation(ACCESS_COARSE_LOCATION)
        if (denied) model().locationStatus(LocationStatus.DENIED)
        else request()
    }

    // Check access when entering Map
    fun bind() {
        val owner = screen.viewLifecycleOwner
        var wasMap = false
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    model().state.map { it.mapMode }.distinctUntilChanged().collect { active ->
                        val trip = model().state.value.trip
                        val entering = active && (!wasMap || trip.status == LocationStatus.IDLE)
                        wasMap = active
                        if (entering && trip.destination == null && trip.status != LocationStatus.PERMISSION && !awaitingSettings) {
                            ensure(focus = false)
                        }
                    }
                }
                model().state.map { state ->
                    val trip = state.trip
                    when {
                        trip.status == LocationStatus.REQUEST -> LocationStatus.REQUEST
                        trip.tracking -> LocationStatus.FINDING
                        else -> LocationStatus.IDLE
                    }
                }.distinctUntilChanged().collectLatest { action ->
                    when (action) {
                        LocationStatus.REQUEST -> request()
                        LocationStatus.FINDING -> follow()
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun access(): LocationStatus {
        val context = screen.requireContext()
        val manager = context.getSystemService(LocationManager::class.java)
        return when {
            manager?.canLocate() != true -> LocationStatus.OFF
            !context.hasLocation(ACCESS_COARSE_LOCATION) -> LocationStatus.DENIED
            !context.hasLocation(ACCESS_FINE_LOCATION) -> LocationStatus.APPROXIMATE
            else -> LocationStatus.FINDING
        }
    }

    fun ensure(focus: Boolean) {
        val status = access()
        if (status == LocationStatus.OFF || status == LocationStatus.DENIED) {
            model().locationStatus(status)
            explain(status, focus)
        } else model().locate(focus)
    }

    private fun request() {
        val status = access()
        model().locationStatus(status)
        if (status == LocationStatus.OFF || status == LocationStatus.DENIED) {
            explain(status, model().state.value.focusUser)
        }
    }

    // Keep manual browsing available
    private fun explain(status: LocationStatus, focus: Boolean) {
        if (prompt?.isShowing == true || screen.view == null) return
        val off = status == LocationStatus.OFF
        val appSettings = denied && !screen.shouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION)
        val action = when {
            off -> R.string.center_enable
            appSettings -> R.string.center_app_settings
            else -> R.string.clinic_allow
        }
        prompt = MaterialAlertDialogBuilder(screen.requireContext(), R.style.ThemeOverlay_Rabi_Location)
            .setTitle(if (off) R.string.center_gps_title else R.string.clinic_map_locate)
            .setMessage(if (off) R.string.center_gps_body else R.string.center_access_body)
            .setPositiveButton(action) { _, _ ->
                if (off || appSettings) openSettings(focus)
                else {
                    model().locationStatus(LocationStatus.PERMISSION, focus)
                    permission.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
                }
            }
            .setNegativeButton(R.string.center_manual, null)
            .setOnDismissListener { prompt = null }
            .show()
    }

    fun resume() {
        val focus = pendingFocus ?: return
        pendingFocus = null
        val status = access()
        if (status == LocationStatus.OFF || status == LocationStatus.DENIED && denied) {
            model().locationStatus(status)
        } else ensure(focus)
    }

    fun unbind() {
        prompt?.dismiss()
        prompt = null
    }

    // Keep inaccurate fixes out of routes
    private suspend fun follow() = coroutineScope {
        val context = screen.requireContext()
        val timeout = launch {
            delay(20_000)
            if (model().state.value.trip.status == LocationStatus.FINDING) {
                model().locationStatus(LocationStatus.UNAVAILABLE)
            }
        }
        context.watchPosition().collect { fix ->
            val precise = context.hasLocation(ACCESS_FINE_LOCATION)
            val age = android.os.SystemClock.elapsedRealtimeNanos() - fix.elapsedRealtimeNanos
            if (age > 30_000_000_000L) return@collect
            if (precise && (!fix.hasAccuracy() || fix.accuracy > 100f)) return@collect
            timeout.cancel()
            val point = ClinicPoint(fix.latitude, fix.longitude)
            if (model().state.value.trip.destination != null && screen.isOffline()) {
                model().locationStatus(LocationStatus.OFFLINE)
            } else {
                val course = fix.bearing.takeIf { fix.hasBearing() && fix.hasSpeed() && fix.speed >= 1f }
                model().onPosition(point, fix.accuracy.toDouble(), precise, course)
            }
        }
        timeout.cancel()
        model().locationStatus(if (access() == LocationStatus.DENIED) LocationStatus.DENIED else LocationStatus.OFF)
    }

    // Help change location access
    fun openSettings(focus: Boolean = model().state.value.focusUser) {
        val context = screen.requireContext()
        val status = model().state.value.trip.status
        val intent = if (status == LocationStatus.OFF) {
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
        }
        try {
            pendingFocus = focus
            screen.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            pendingFocus = null
            model().locationStatus(LocationStatus.UNAVAILABLE)
        }
    }
}
