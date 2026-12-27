package com.rabicheck.app.viewmodel.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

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

    fun remainingMs(elapsedMs: Long): Long {
        if (panel.value != QuickPanel.COUNTDOWN) return 0
        val remaining = (saved.get<Long>("deadline") ?: 0L) - elapsedMs
        if (remaining > DURATION_MS) {
            // elapsedRealtime resets on reboot.
            openWash()
            return 0
        }
        if (remaining <= 0) saved["panel"] = QuickPanel.FINISHED
        return remaining.coerceAtLeast(0)
    }

    private companion object {
        const val DURATION_MS = 15 * 60 * 1000L
    }
}
