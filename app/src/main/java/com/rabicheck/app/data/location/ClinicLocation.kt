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

internal fun LocationManager.canLocate(): Boolean =
    LocationManagerCompat.isLocationEnabled(this) &&
        (isProviderEnabled(LocationManager.GPS_PROVIDER) || isProviderEnabled(LocationManager.NETWORK_PROVIDER))

// Stop updates when Centers closes
internal fun Context.watchPosition(): Flow<Location> = callbackFlow {
    val manager = getSystemService(LocationManager::class.java)
    if (manager == null || !manager.canLocate()) {
        close()
        return@callbackFlow
    }
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            trySend(location)
        }

        override fun onProviderDisabled(provider: String) {
            if (!manager.canLocate()) close()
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
            manager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper())
            listening = true
        } catch (_: SecurityException) {
            continue
        }
    }
    if (!listening) close()
    awaitClose { manager.removeUpdates(listener) }
}
