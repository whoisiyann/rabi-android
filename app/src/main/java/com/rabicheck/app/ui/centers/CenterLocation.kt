package com.rabicheck.app.ui.centers

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.location.LocationManager
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.location.LocationManagerCompat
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
    private val permission = screen.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (model().state.value.trip.status == LocationStatus.PERMISSION) checkPermission()
    }

    // Request access only after a tap
    fun bind() {
        val owner = screen.viewLifecycleOwner
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model().state.map { state ->
                    val trip = state.trip
                    when {
                        trip.status == LocationStatus.REQUEST && !state.loading -> LocationStatus.REQUEST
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

    private fun request() {
        val context = screen.requireContext()
        if (context.hasLocation(ACCESS_FINE_LOCATION)) {
            checkPermission()
        } else {
            model().locationStatus(LocationStatus.PERMISSION)
            permission.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
        }
    }

    private fun checkPermission() {
        val context = screen.requireContext()
        val manager = context.getSystemService(LocationManager::class.java)
        val status = when {
            !context.hasLocation(ACCESS_COARSE_LOCATION) -> LocationStatus.DENIED
            manager == null || !LocationManagerCompat.isLocationEnabled(manager) -> LocationStatus.OFF
            !context.hasLocation(ACCESS_FINE_LOCATION) -> LocationStatus.APPROXIMATE
            else -> LocationStatus.FINDING
        }
        model().locationStatus(status)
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
            if (precise && (!fix.hasAccuracy() || fix.accuracy > 100f)) return@collect
            timeout.cancel()
            val point = ClinicPoint(fix.latitude, fix.longitude)
            if (model().state.value.trip.destination != null && screen.isOffline()) {
                model().locationStatus(LocationStatus.OFFLINE)
            } else {
                model().onPosition(point, fix.accuracy.toDouble(), precise)
            }
        }
        timeout.cancel()
        model().locationStatus(LocationStatus.OFF)
    }

    // Help change location access
    fun openSettings() {
        val context = screen.requireContext()
        val status = model().state.value.trip.status
        val intent = if (status == LocationStatus.OFF) {
            Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
        }
        try {
            screen.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            model().locationStatus(LocationStatus.UNAVAILABLE)
        }
    }
}
