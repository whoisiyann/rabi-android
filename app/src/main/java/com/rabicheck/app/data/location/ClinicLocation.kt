package com.rabicheck.app.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun Context.hasLocation(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

// Stop updates when Centers closes
internal fun Context.watchPosition(): Flow<Location> = callbackFlow {
    val manager = getSystemService(LocationManager::class.java)
    if (manager == null || !LocationManagerCompat.isLocationEnabled(manager)) {
        close()
        return@callbackFlow
    }
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            trySend(location)
        }

        override fun onProviderDisabled(provider: String) {
            if (!LocationManagerCompat.isLocationEnabled(manager)) close()
        }

        override fun onProviderEnabled(provider: String) = Unit
        @Deprecated("Required on older phones")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }
    if (!hasLocation(Manifest.permission.ACCESS_COARSE_LOCATION)) {
        close()
        return@callbackFlow
    }

    // Use available foreground location providers
    var listening = false
    for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
        if (!manager.isProviderEnabled(provider)) continue
        try {
            manager.requestLocationUpdates(provider, 4000L, 10f, listener, Looper.getMainLooper())
            listening = true
        } catch (_: SecurityException) {
            close()
            break
        }
    }
    if (!listening) close()
    awaitClose { manager.removeUpdates(listener) }
}
