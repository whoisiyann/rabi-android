package com.rabicheck.app.data.remote

import com.rabicheck.app.data.model.ClinicPoint
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsrmClientTest {
    private val start = ClinicPoint(16.0, 120.0)
    private val end = ClinicPoint(16.001, 120.005)
    private val url = "https://routing.example.org/map/"
    private val reply = """
        {"code":"Ok","routes":[{"distance":725.3,"duration":97.5,"legs":[{"steps":[
            {"maneuver":{"type":"depart"},"distance":380.0,"name":"Test Road"},
            {"maneuver":{"type":"turn","modifier":"left"},"distance":345.3,"name":"Test Lane"},
            {"maneuver":{"type":"arrive"},"distance":0,"name":""}]}],
        "geometry":{"type":"LineString","coordinates":[[120,16],[120.003,16.002],[120.005,16.001]]}}],
        "waypoints":[]}
    """.trimIndent()

    @Test
    fun requestsOnlyDrivingDirectionsAndKeepsEveryRoadPoint() = runTest {
        lateinit var request: Request
        val client = client { call ->
            request = call.request()
            response(request)
        }
        val route = client.route(start, end)
        assertEquals("routing.example.org", request.url.host)
        assertEquals(
            "/map/route/v1/driving/120.000000,16.000000;120.005000,16.001000",
            request.url.encodedPath,
        )
        assertEquals("full", request.url.queryParameter("overview"))
        assertEquals("true", request.url.queryParameter("steps"))
        assertEquals("Test Road", route.currentStep(start)?.name)
        assertEquals("left", route.currentStep(route.points[1])?.modifier)
        assertEquals("arrive", route.currentStep(end)?.type)
        assertEquals("geojson", request.url.queryParameter("geometries"))
        assertTrue(request.header("User-Agent").orEmpty().contains("com.rabicheck.app"))
        assertTrue(request.cacheControl.noStore)
        assertEquals(listOf(start, ClinicPoint(16.002, 120.003), end), route.points)
        assertEquals(725.3, route.distanceMeters, 0.01)
        assertEquals(97.5, route.durationSeconds, 0.01)
    }

    @Test
    fun refusesUnsafeServersAndInvalidLocationsBeforeSending() = runTest {
        var sent = false
        val calls = OkHttpClient.Builder().addInterceptor {
            sent = true
            response(it.request())
        }.build()
        for (base in listOf("http://routing.example.org", "https://user@example.org", "${url}?id=1", "invalid")) {
            expectFailure(OsrmClient(base, calls))
        }
        expectFailure(OsrmClient(url, calls), ClinicPoint(91.0, 0.0))
        expectFailure(OsrmClient(url, calls), ClinicPoint(16.0, Double.NaN))
        assertFalse(sent)
    }

    @Test
    fun rejectsUnusableRoadsInsteadOfConnectingTheEndpoints() = runTest {
        val invalid = listOf(
            "no response",
            """{"code":"Ok","routes":[]}""",
            reply.replace("Ok", "NoRoute"),
            reply.replace("LineString", "Polygon"),
            reply.replace("[120.003,16.002]", "[181,16.002]"),
            reply.replace("[120.003,16.002]", "[120.003]"),
            reply.replace("[120.003,16.002]", """["120.003",16.002]"""),
            reply.replace("[120.003,16.002],[120.005,16.001]", "[120,16]"),
            reply.replace(",[120.003,16.002],[120.005,16.001]", ""),
            reply.replace("725.3", "-20"),
            reply.replace("97.5", "1e999"),
            reply.replace("97.5", "null"),
        )
        for (body in invalid) {
            expectFailure(client { response(it.request(), body) })
        }
    }

    @Test
    fun hidesLocationsAndServerMessagesOnFailure() = runTest {
        expectFailure(client { throw SocketTimeoutException(it.request().url.toString()) })
        expectFailure(client { response(it.request(), reply, 503) })
        expectFailure(client { response(it.request(), "120.005,16.001") })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun spacesConcurrentRequestsEvenAfterFailure() = runTest {
        val gate = RouteRequestGate(testScheduler.timeSource)
        val failed = client(gate) { response(it.request(), reply, 429) }
        val next = client(gate) { response(it.request()) }
        val first = launch { expectFailure(failed) }
        val second = async { next.route(start, end) }
        first.join()
        second.await()
        assertEquals(1000L, testScheduler.currentTime)
    }

    @Test
    fun cancellingDirectionsStopsTheNetworkCall() = runBlocking {
        val started = CompletableDeferred<Call>()
        val release = CountDownLatch(1)
        val client = client { call ->
            started.complete(call)
            release.await(5, TimeUnit.SECONDS)
            throw IOException()
        }
        val job = launch { client.route(start, end) }
        val call = withTimeout(5000) { started.await() }
        job.cancelAndJoin()
        release.countDown()
        assertTrue(call.isCanceled())
    }

    private suspend fun expectFailure(client: OsrmClient, from: ClinicPoint = start) {
        try {
            client.route(from, end)
            throw AssertionError("Expected route failure")
        } catch (error: IOException) {
            assertFalse(error.message.orEmpty().contains("120"))
            assertNull(error.cause)
        }
    }

    private fun client(gate: RouteRequestGate = RouteRequestGate(), respond: (Call) -> Response): OsrmClient {
        val calls = OkHttpClient.Builder().addInterceptor { respond(it.call()) }.build()
        return OsrmClient(url, calls, gate)
    }

    private fun response(request: Request, body: String = reply, status: Int = 200): Response =
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(status)
            .message("Test")
            .body(body.toResponseBody())
            .build()
}
