package com.rabicheck.app.viewmodel.towns

import com.rabicheck.app.MainDispatcherRule
import com.rabicheck.app.data.location.matchLocation
import com.rabicheck.app.data.model.Town
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LocationViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val demo = Town("a", "Demo City")
    private val sample = Town("b", "Santa Sample")
    private val items = listOf(demo, sample)

    @Test
    fun manualAreaWinsOverInFlightLocationAndCanBeCleared() = runTest {
        val model = LocationViewModel { delay(400); demo }
        model.locate()
        runCurrent()
        model.chooseTown(sample)
        advanceUntilIdle()
        assertEquals(sample, model.selectedTown.value)
        assertEquals(LocationState.Idle, model.uiState.value)
        model.chooseTown(null)
        assertNull(model.selectedTown.value)
    }

    @Test
    fun onlySuccessfulLookupReplacesTheDraft() = runTest {
        var result: Town? = null
        val model = LocationViewModel { result }
        model.chooseTown(sample)
        model.reset(denied = true)
        assertEquals(sample, model.selectedTown.value)
        model.locate()
        advanceUntilIdle()
        assertEquals(sample, model.selectedTown.value)
        result = demo
        model.locate()
        advanceUntilIdle()
        assertEquals(demo, model.selectedTown.value)
    }

    @Test
    fun handlesCityAndMunicipalityAliases() {
        assertEquals(demo, items.matchLocation("PH", "Pangasinan", "City of Demo"))
        assertEquals(demo, items.matchLocation("ph", "PANGASINAN", "demo"))
        assertEquals(sample, items.matchLocation("PH", "Province of Pangasinan", "Sta. Sample"))
    }

    @Test
    fun rejectsMissingAmbiguousOrOutOfProvinceResults() {
        assertNull(items.matchLocation(null, "Pangasinan", "Demo"))
        assertNull(items.matchLocation("PH", null, "Demo"))
        assertNull(items.matchLocation("PH", "Other province", "Demo City"))
        assertNull(items.matchLocation("PH", "Pangasinan", "Dem"))
        assertNull((items + demo.copy(id = "c")).matchLocation("PH", "Pangasinan", "Demo"))
    }

    @Test
    fun locationRequiresAnExplicitRequestAndIgnoresRepeatedTaps() = runTest {
        var calls = 0
        val model = LocationViewModel {
            calls++
            demo
        }
        assertEquals(0, calls)
        model.locate()
        model.locate()
        assertEquals(LocationState.Finding, model.uiState.value)
        runCurrent()
        assertEquals(LocationState.Located(demo), model.uiState.value)
        assertEquals(1, calls)
    }

    @Test
    fun manualChoiceCancelsLateResult() = runTest {
        val model = LocationViewModel {
            delay(500)
            demo
        }
        model.locate()
        runCurrent()
        model.reset()
        advanceUntilIdle()
        assertEquals(LocationState.Idle, model.uiState.value)
    }

    @Test
    fun slowLookupTimesOut() = runTest {
        val model = LocationViewModel {
            delay(60_000)
            demo
        }
        model.locate()
        advanceUntilIdle()
        assertEquals(LocationState.Unavailable, model.uiState.value)
    }

    @Test
    fun distinguishesRevokedPermissionFromOfflineAndNoMatch() = runTest {
        var attempt = 0
        val model = LocationViewModel {
            when (++attempt) {
                1 -> throw SecurityException()
                2 -> throw IOException()
                else -> null
            }
        }
        model.locate()
        runCurrent()
        assertEquals(LocationState.Denied, model.uiState.value)
        repeat(2) {
            model.locate()
            runCurrent()
            assertEquals(LocationState.Unavailable, model.uiState.value)
        }
    }
}
