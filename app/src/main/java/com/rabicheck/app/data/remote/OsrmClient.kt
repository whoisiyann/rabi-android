package com.rabicheck.app.data.remote

import com.rabicheck.app.BuildConfig
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.RoadRoute
import com.rabicheck.app.data.model.RoadStep
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.CacheControl
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

private const val MAX_ROUTE_BYTES = 2_000_000L
private val sharedGate = RouteRequestGate()
private val routeCalls by lazy {
    OkHttpClient.Builder()
        .callTimeout(15, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .addNetworkInterceptor { chain ->
            // Prevent automatic repeat requests
            val response = chain.proceed(chain.request())
            if (!response.isSuccessful) {
                response.close()
                throw IOException("Route unavailable")
            }
            response
        }
        .build()
}

// Space requests across all screens
internal class RouteRequestGate(private val clock: TimeSource = TimeSource.Monotonic) {
    private val lock = Mutex()
    private var lastFinished: TimeMark? = null

    suspend fun request(load: suspend () -> RoadRoute): RoadRoute = lock.withLock {
        lastFinished?.let { delay(1.seconds - it.elapsedNow()) }
        try {
            load()
        } finally {
            lastFinished = clock.markNow()
        }
    }
}

internal class OsrmClient(
    private val baseUrl: String = BuildConfig.OSRM_BASE_URL,
    private val calls: Call.Factory = routeCalls,
    private val gate: RouteRequestGate = sharedGate,
) {
    // Keep private details out of errors
    suspend fun route(start: ClinicPoint, destination: ClinicPoint): RoadRoute {
        try {
            val request = directionsRequest(start, destination)
            return gate.request { calls.newCall(request).loadRoute() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            throw IOException("Route unavailable")
        }
    }

    // Ask for the complete driving route
    private fun directionsRequest(start: ClinicPoint, destination: ClinicPoint): Request {
        val base = baseUrl.trimEnd('/').toHttpUrl()
        require(base.isHttps && base.username.isEmpty() && base.password.isEmpty())
        require(base.query == null && base.fragment == null)
        val url = base.newBuilder()
            .addPathSegments("route/v1/driving")
            .addPathSegment("${start.coordinates()};${destination.coordinates()}")
            .addQueryParameter("overview", "full")
            .addQueryParameter("steps", "true")
            .addQueryParameter("geometries", "geojson")
            .build()
        return Request.Builder()
            .url(url)
            .header("User-Agent", "Rabi/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})")
            .cacheControl(CacheControl.Builder().noStore().build())
            .build()
    }

    private fun ClinicPoint.coordinates(): String {
        requireValidPoint()
        return String.format(Locale.US, "%.6f,%.6f", longitude, latitude)
    }
}

// Stop the request when cancelled
private suspend fun Call.loadRoute(): RoadRoute = suspendCancellableCoroutine { waiting ->
    waiting.invokeOnCancellation { cancel() }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            waiting.resumeWithException(IOException("Route unavailable"))
        }

        override fun onResponse(call: Call, response: Response) {
            val result = try {
                response.use {
                    check(it.isSuccessful)
                    val source = checkNotNull(it.body).source()
                    check(!source.request(MAX_ROUTE_BYTES + 1))
                    readRoute(source.readUtf8())
                }
            } catch (_: Exception) {
                waiting.resumeWithException(IOException("Route unavailable"))
                return
            }
            waiting.resume(result)
        }
    })
}

// Reject missing or broken roads
private fun readRoute(body: String): RoadRoute {
    val reply = Json.parseToJsonElement(body).jsonObject
    require(reply.getValue("code").jsonPrimitive.content == "Ok")
    val route = reply.getValue("routes").jsonArray.first().jsonObject
    val geometry = route.getValue("geometry").jsonObject
    require(geometry.getValue("type").jsonPrimitive.content == "LineString")
    val points = geometry.getValue("coordinates").jsonArray.map { item ->
        val pair = item.jsonArray
        require(pair.size == 2)
        ClinicPoint(pair[1].number(), pair[0].number()).apply { requireValidPoint() }
    }
    require(points.size >= 2 && points.any { it != points.first() })
    val distance = route.getValue("distance").number()
    val duration = route.getValue("duration").number()
    require(distance > 0 && duration > 0)
    val steps = route["legs"]?.jsonArray.orEmpty().flatMap { leg ->
        leg.jsonObject["steps"]?.jsonArray.orEmpty().map { element ->
            val step = element.jsonObject
            val maneuver = step.getValue("maneuver").jsonObject
            RoadStep(
                maneuver.getValue("type").jsonPrimitive.content,
                maneuver["modifier"]?.jsonPrimitive?.content.orEmpty(),
                step["name"]?.jsonPrimitive?.content.orEmpty(),
                step.getValue("distance").number().also { require(it >= 0) },
            )
        }
    }
    return RoadRoute(points, distance, duration, steps)
}

private fun ClinicPoint.requireValidPoint() {
    require(latitude in -90.0..90.0 && longitude in -180.0..180.0)
}

private fun JsonElement.number(): Double {
    require(!jsonPrimitive.isString)
    val value = jsonPrimitive.double
    require(value.isFinite())
    return value
}
