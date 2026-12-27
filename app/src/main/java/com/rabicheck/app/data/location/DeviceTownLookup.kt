package com.rabicheck.app.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.repository.TownRepository
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

internal class DeviceTownLookup(
    private val context: Context,
    private val repository: TownRepository,
) {
    suspend fun find(): Town? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        if (!LocationManagerCompat.isLocationEnabled(manager) || !Geocoder.isPresent()) return null
        val location = currentLocation(manager) ?: return null
        val address = Geocoder(context, Locale.ENGLISH).resolve(location) ?: return null
        return repository.getTowns().matchLocation(
            address.countryCode,
            address.subAdminArea ?: address.adminArea,
            address.locality,
        )
    }

    private suspend fun currentLocation(manager: LocationManager): Location? {
        val provider = when {
            Build.VERSION.SDK_INT >= 31 && manager.isProviderEnabled(LocationManager.FUSED_PROVIDER) ->
                LocationManager.FUSED_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> return null
        }
        return suspendCancellableCoroutine { continuation ->
            val permission = Manifest.permission.ACCESS_COARSE_LOCATION
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            LocationManagerCompat.getCurrentLocation(
                manager, provider, signal, ContextCompat.getMainExecutor(context),
            ) { continuation.resume(it) }
        }
    }

    private suspend fun Geocoder.resolve(point: Location): Address? {
        if (Build.VERSION.SDK_INT < 33) {
            return withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                getFromLocation(point.latitude, point.longitude, 1)?.firstOrNull()
            }
        }
        return suspendCancellableCoroutine { continuation ->
            getFromLocation(point.latitude, point.longitude, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    continuation.resume(addresses.firstOrNull())
                }

                override fun onError(errorMessage: String?) {
                    continuation.resume(null)
                }
            })
        }
    }
}
