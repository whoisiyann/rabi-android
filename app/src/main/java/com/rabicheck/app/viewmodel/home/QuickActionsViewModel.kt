package com.rabicheck.app.viewmodel.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class QuickPanel { MENU, EMERGENCY, WASH, COUNTDOWN, FINISHED }

class QuickActionsViewModel(private val saved: SavedStateHandle) : ViewModel() {
    val panel = saved.getStateFlow(
        "panel",
        if (saved.get<Boolean>("openWash") == true) QuickPanel.WASH else QuickPanel.MENU,
    )

    fun openEmergency() {
        saved["panel"] = QuickPanel.EMERGENCY
    }

    fun openWash() {
        saved["panel"] = QuickPanel.WASH
    }

    fun startTimer(elapsedMs: Long) {
        if (panel.value != QuickPanel.WASH) return
        saved["deadline"] = elapsedMs + DURATION_MS
        saved["panel"] = QuickPanel.COUNTDOWN
    }

    // G02 and G03 alternate in the prototype. One deadline drives both ticks on Android.
    fun countdownSeconds(elapsedMs: () -> Long): Flow<Int> = flow {
        while (panel.value == QuickPanel.COUNTDOWN) {
            val remaining = remainingMs(elapsedMs())
            if (remaining == 0L) break
            emit(((remaining + 999) / 1000).toInt())
            delay((remaining - 1) % 1000 + 1)
        }
    }

    fun remainingMs(elapsedMs: Long): Long {
        if (panel.value != QuickPanel.COUNTDOWN) return 0
        val deadline = saved.get<Long>("deadline")
        if (deadline == null || elapsedMs < deadline - DURATION_MS) {
            // A missing deadline or reset elapsed clock cannot establish completion.
            openWash()
            return 0
        }
        val remaining = deadline - elapsedMs
        if (remaining <= 0) saved["panel"] = QuickPanel.FINISHED
        return remaining.coerceAtLeast(0)
    }

    private companion object {
        const val DURATION_MS = 15 * 60 * 1000L
    }
}
