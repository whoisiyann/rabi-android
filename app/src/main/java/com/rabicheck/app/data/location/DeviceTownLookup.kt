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
    // Find current town
    suspend fun find(): Town? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        if (!LocationManagerCompat.isLocationEnabled(manager)) return null
        if (!Geocoder.isPresent()) return null

        val location = currentLocation(manager) ?: return null
        val geocoder = Geocoder(context, Locale.ENGLISH)
        val address = geocoder.resolve(location) ?: return null

        val towns = repository.getTowns()
        val country = address.countryCode
        val province = address.subAdminArea ?: address.adminArea
        return towns.matchLocation(country, province, address.locality)
    }

    // Choose location provider
    private fun chooseProvider(manager: LocationManager): String? {
        if (Build.VERSION.SDK_INT >= 31 && manager.isProviderEnabled(LocationManager.FUSED_PROVIDER)) {
            return LocationManager.FUSED_PROVIDER
        }
        if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            return LocationManager.NETWORK_PROVIDER
        }
        return null
    }

    // Wait for approximate location
    private suspend fun currentLocation(manager: LocationManager): Location? {
        val provider = chooseProvider(manager) ?: return null
        return suspendCancellableCoroutine { continuation ->
            val permission = Manifest.permission.ACCESS_COARSE_LOCATION
            if (ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            val executor = ContextCompat.getMainExecutor(context)
            LocationManagerCompat.getCurrentLocation(manager, provider, signal, executor) { location ->
                continuation.resume(location)
            }
        }
    }

    // Find address from coordinates
    private suspend fun Geocoder.resolve(point: Location): Address? {
        if (Build.VERSION.SDK_INT < 33) {
            return withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                val addresses = getFromLocation(point.latitude, point.longitude, 1)
                addresses?.firstOrNull()
            }
        }

        return suspendCancellableCoroutine { continuation ->
            val listener = object : Geocoder.GeocodeListener {
                // Use first address
                override fun onGeocode(addresses: MutableList<Address>) {
                    continuation.resume(addresses.firstOrNull())
                }

                // Return no address
                override fun onError(errorMessage: String?) {
                    continuation.resume(null)
                }
            }
            getFromLocation(point.latitude, point.longitude, 1, listener)
        }
    }
}
