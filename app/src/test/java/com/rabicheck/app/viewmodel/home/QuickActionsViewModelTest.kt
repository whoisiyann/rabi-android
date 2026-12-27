package com.rabicheck.app.viewmodel.home

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickActionsViewModelTest {
    @Test
    fun guideEntersWashWithoutStartingOrResettingTheTimer() {
        val saved = SavedStateHandle(mapOf("openWash" to true))
        val model = QuickActionsViewModel(saved)
        assertEquals(QuickPanel.WASH, model.panel.value)
        assertEquals(0L, model.remainingMs(100L))
        model.startTimer(1_000L)
        val restored = QuickActionsViewModel(saved)
        assertEquals(QuickPanel.COUNTDOWN, restored.panel.value)
        assertEquals(899_000L, restored.remainingMs(2_000L))
    }

    @Test
    fun timerStartsOnlyFromWashAndDoesNotRestartOnDoubleTap() {
        val model = QuickActionsViewModel(SavedStateHandle())
        assertEquals(QuickPanel.MENU, model.panel.value)
        model.openEmergency()
        model.startTimer(100L)
        assertEquals(QuickPanel.EMERGENCY, model.panel.value)
        model.openWash()
        model.startTimer(1_000L)
        model.startTimer(2_000L)
        assertEquals(899_000L, model.remainingMs(2_000L))
    }

    @Test
    fun elapsedTimeIncludesBackgroundAndRestoresAfterRecreation() {
        val saved = SavedStateHandle()
        val model = QuickActionsViewModel(saved)
        model.openWash()
        model.startTimer(50_000L)
        assertEquals(900_000L, model.remainingMs(50_000L))
        val restored = QuickActionsViewModel(saved)
        assertEquals(1L, restored.remainingMs(949_999L))
        assertEquals(QuickPanel.COUNTDOWN, restored.panel.value)
        assertEquals(0L, restored.remainingMs(950_000L))
        assertEquals(QuickPanel.FINISHED, restored.panel.value)
        assertEquals(QuickPanel.FINISHED, QuickActionsViewModel(saved).panel.value)
    }

    @Test
    fun resetClockCannotAddTimeOrReportCompletion() {
        val model = QuickActionsViewModel(SavedStateHandle())
        model.openWash()
        model.startTimer(1_000_000L)
        assertEquals(0L, model.remainingMs(100L))
        assertEquals(QuickPanel.WASH, model.panel.value)
    }
}
