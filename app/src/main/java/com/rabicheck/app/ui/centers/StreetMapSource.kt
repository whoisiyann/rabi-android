package com.rabicheck.app.ui.centers

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.AttributeSet
import android.view.MotionEvent
import android.widget.FrameLayout
import androidx.core.content.getSystemService
import com.rabicheck.app.BuildConfig
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

internal class StreetMapSource(
    val network: (Context) -> Flow<Boolean>,
    val create: (ViewCenterMapBinding, StateFlow<CenterListState>) -> StreetMap?,
)

// Identify map requests
private val tileClient by lazy {
    OkHttpClient.Builder().addInterceptor { chain ->
        val original = chain.request()
        val request = original.newBuilder()
            .header("User-Agent", "Rabi/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})")
            .build()
        chain.proceed(request)
    }.build()
}

internal val osmStreetMaps = StreetMapSource(::connectivity) { view, state ->
    try {
        MapLibre.getInstance(view.root.context.applicationContext)
        HttpRequestUtil.setOkHttpClient(tileClient)
        MapLibreClinicMap(view, state)
    } catch (_: RuntimeException) {
        null
    } catch (_: LinkageError) {
        // Keep offline map available
        null
    }
}

// Watch internet connection
private fun connectivity(context: Context): Flow<Boolean> = callbackFlow {
    val manager = context.getSystemService<ConnectivityManager>()
    if (manager == null) {
        close()
        return@callbackFlow
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
        // Check internet access
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        }
        // Report lost connection
        override fun onLost(network: Network) {
            trySend(false)
        }
    }
    try {
        manager.registerDefaultNetworkCallback(callback)
    } catch (_: RuntimeException) {
        close()
        return@callbackFlow
    }
    awaitClose { manager.unregisterNetworkCallback(callback) }
}

// Limit gestures to map
internal class StreetMapFrame(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    var interactive = false
        // Update map accessibility
        set(value) {
            field = value
            importantForAccessibility = if (value) IMPORTANT_FOR_ACCESSIBILITY_AUTO
                else IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }

    // Handle map gestures
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (!interactive) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent.requestDisallowInterceptTouchEvent(true)
        return super.dispatchTouchEvent(event)
    }
}
