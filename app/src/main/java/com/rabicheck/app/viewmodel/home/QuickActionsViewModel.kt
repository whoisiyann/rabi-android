package com.rabicheck.app.viewmodel.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class QuickPanel { MENU, EMERGENCY, WASH, COUNTDOWN, FINISHED }

class QuickActionsViewModel(private val saved: SavedStateHandle) : ViewModel() {
    val panel = saved.getStateFlow("panel", initialPanel())

    // Choose starting panel
    private fun initialPanel(): QuickPanel {
        val openWash = saved.get<Boolean>("openWash")
        return if (openWash == true) QuickPanel.WASH else QuickPanel.MENU
    }

    // Show emergency help
    fun openEmergency() {
        saved["panel"] = QuickPanel.EMERGENCY
    }

    // Show wash instructions
    fun openWash() {
        saved["panel"] = QuickPanel.WASH
    }

    // Start wash timer
    fun startTimer(elapsedMs: Long) {
        if (panel.value != QuickPanel.WASH) return
        saved["deadline"] = elapsedMs + DURATION_MS
        saved["panel"] = QuickPanel.COUNTDOWN
    }

    // Show remaining seconds
    fun countdownSeconds(elapsedMs: () -> Long): Flow<Int> = flow {
        while (panel.value == QuickPanel.COUNTDOWN) {
            // One shared deadline
            val remaining = remainingMs(elapsedMs())
            if (remaining == 0L) break

            val secondsLeft = (remaining + 999) / 1000
            emit(secondsLeft.toInt())

            val nextTickMs = (remaining - 1) % 1000 + 1
            delay(nextTickMs)
        }
    }

    // Calculate remaining time
    fun remainingMs(elapsedMs: Long): Long {
        if (panel.value != QuickPanel.COUNTDOWN) return 0
        val deadline = saved.get<Long>("deadline")
        if (deadline == null || elapsedMs < deadline - DURATION_MS) {
            // Timer completion unknown
            openWash()
            return 0
        }
        val remaining = deadline - elapsedMs
        if (remaining <= 0) {
            saved["panel"] = QuickPanel.FINISHED
        }
        return remaining.coerceAtLeast(0)
    }

    private companion object {
        const val DURATION_MS = 15 * 60 * 1000L
    }
}
