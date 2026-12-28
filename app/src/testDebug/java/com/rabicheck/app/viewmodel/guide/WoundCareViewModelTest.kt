package com.rabicheck.app.viewmodel.guide

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WoundCareViewModelTest {
    @Test
    fun stepsAreReversibleAndNeverRequireATimer() {
        val model = WoundCareViewModel(SavedStateHandle())
        assertFalse(model.back())
        for (step in CareStep.entries) {
            assertEquals(step, model.uiState.value.step)
            model.next()
        }
        assertEquals(CareStep.REPORT, model.uiState.value.step)
        assertNull(model.uiState.value.reported)
        for (step in CareStep.entries.reversed().drop(1)) {
            assertTrue(model.back())
            assertEquals(step, model.uiState.value.step)
        }
        assertFalse(model.back())
    }

    @Test
    fun actualWashingIsExplicitEditableAndNeverSavedWithThePage() {
        val saved = SavedStateHandle()
        val model = WoundCareViewModel(saved)
        model.report(WashDuration.AT_LEAST_15_MINUTES)
        assertNull(model.uiState.value.reported)
        repeat(3) { model.next() }
        for (answer in WashDuration.entries) {
            model.report(answer)
            assertEquals(answer, model.uiState.value.reported)
        }
        model.back()
        model.next()
        assertEquals(WashDuration.UNSURE, model.uiState.value.reported)
        val restored = WoundCareViewModel(saved)
        assertEquals(CareStep.REPORT, restored.uiState.value.step)
        assertNull(restored.uiState.value.reported)
        assertEquals(setOf("step"), saved.keys())
    }
}
