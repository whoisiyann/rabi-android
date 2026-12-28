package com.rabicheck.app.ui.centers

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapSessionTest {
    private val online = MutableStateFlow(true)
    private var live = false
    private val layers = mutableListOf<Layer>()
    private class Layer : StreetMap {
        lateinit var loaded: () -> Unit
        lateinit var failed: () -> Unit
        var closed = false
        override fun load(onLoaded: () -> Unit, onError: () -> Unit) {
            loaded = onLoaded
            failed = onError
        }
        override fun close() { closed = true }
    }

    @Test fun missingConfigurationOrServicesNeverHidesTheRegionalMap() = runTest {
        runMapSession(false, online, { error("No key") }) { live = it }
        var attempted = false
        backgroundScope.launch {
            runMapSession(true, online, { attempted = true; null }) { live = it }
        }
        runCurrent()
        assertTrue(attempted)
        assertFalse(live)
    }

    @Test fun onlyLoadedTilesReplaceFallbackAndDisconnectCancelsTheLayer() = runTest {
        online.value = false
        val job = backgroundScope.launch {
            runMapSession(true, online, { Layer().also(layers::add) }) { live = it }
        }
        runCurrent()
        assertTrue(layers.isEmpty())
        online.value = true
        runCurrent()
        assertFalse(live)
        layers.single().loaded()
        runCurrent()
        assertTrue(live)
        online.value = false
        runCurrent()
        assertFalse(live)
        assertTrue(layers.single().closed)
        online.value = true
        runCurrent()
        layers.last().loaded()
        runCurrent()
        assertTrue(live)
        job.cancelAndJoin()
        assertTrue(layers.last().closed)
        assertFalse(live)
    }

    @Test fun timeoutIgnoresLateTilesAndRendererFailureReturnsToFallback() = runTest {
        backgroundScope.launch {
            runMapSession(true, online, { Layer().also(layers::add) }) { live = it }
        }
        advanceTimeBy(12_001)
        val expired = layers.single()
        assertTrue(expired.closed)
        online.value = false
        runCurrent()
        online.value = true
        runCurrent()
        expired.loaded()
        runCurrent()
        assertFalse(live)
        layers.last().loaded()
        runCurrent()
        assertTrue(live)
        layers.last().failed()
        runCurrent()
        assertFalse(live)
        assertTrue(layers.last().closed)
    }

    @Test fun aFailingSdkPauseCannotBlockStopOrDestroy() {
        val steps = mutableListOf<String>()
        releaseMap(
            { steps += "pause"; error("Renderer disconnected") },
            { steps += "stop"; error("Service unavailable") },
            { steps += "destroy" },
        )
        assertEquals(listOf("pause", "stop", "destroy"), steps)
    }
}
