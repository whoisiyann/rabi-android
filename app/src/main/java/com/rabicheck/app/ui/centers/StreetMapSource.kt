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

// MapLibre manages its disk cache and conditional requests. Only override the app identity.
private val tileClient by lazy {
    OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request().newBuilder()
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
        // The packaged map is independent of the native renderer.
        null
    }
}

private fun connectivity(context: Context): Flow<Boolean> = callbackFlow {
    val manager = context.getSystemService<ConnectivityManager>() ?: run {
        close()
        return@callbackFlow
    }
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
            trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        }
        override fun onLost(network: Network) { trySend(false) }
    }
    try {
        manager.registerDefaultNetworkCallback(callback)
    } catch (_: RuntimeException) {
        close()
        return@callbackFlow
    }
    awaitClose { manager.unregisterNetworkCallback(callback) }
}

// Keep gestures inside the map while leaving the header and caption available for scrolling.
internal class StreetMapFrame(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    var interactive = false
        set(value) {
            field = value
            importantForAccessibility = if (value) IMPORTANT_FOR_ACCESSIBILITY_AUTO
                else IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (!interactive) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent.requestDisallowInterceptTouchEvent(true)
        return super.dispatchTouchEvent(event)
    }
}
