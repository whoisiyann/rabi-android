package com.rabicheck.app.viewmodel.home

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickActionsViewModelTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun countdownShowsEachSecondOnceAndReplacesZeroWithCompletion() = runTest {
        val model = QuickActionsViewModel(SavedStateHandle())
        model.openWash()
        model.startTimer(0L)
        val ticks = model.countdownSeconds { testScheduler.currentTime }.toList()
        assertEquals((900 downTo 1).toList(), ticks)
        assertEquals(900_000L, testScheduler.currentTime)
        assertEquals(QuickPanel.FINISHED, model.panel.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun returningMidSecondUsesOriginalDeadlineAndSkipsMissedTicks() = runTest {
        val saved = SavedStateHandle()
        val model = QuickActionsViewModel(saved)
        model.openWash()
        model.startTimer(0L)
        assertEquals(listOf(900, 899), model.countdownSeconds { testScheduler.currentTime }.take(2).toList())
        testScheduler.advanceTimeBy(897_750L)
        val restored = QuickActionsViewModel(saved)
        assertEquals(listOf(2, 1), restored.countdownSeconds { testScheduler.currentTime }.toList())
        assertEquals(900_000L, testScheduler.currentTime)
        assertEquals(QuickPanel.FINISHED, restored.panel.value)
    }

    @Test
    fun missingDeadlineAsksToStartAgainInsteadOfClaimingCompletion() = runTest {
        val saved = SavedStateHandle(mapOf("panel" to QuickPanel.COUNTDOWN))
        val restored = QuickActionsViewModel(saved)
        assertEquals(emptyList<Int>(), restored.countdownSeconds { 999_999L }.toList())
        assertEquals(QuickPanel.WASH, restored.panel.value)
    }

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
