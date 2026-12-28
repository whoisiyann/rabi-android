package com.rabicheck.app.viewmodel.guide

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CareStep { WASH, ANTISEPTIC, DRESSING, REPORT }

enum class WashDuration { AT_LEAST_15_MINUTES, UNDER_15_MINUTES, NOT_YET, UNSURE }

data class WoundCareState(
    val step: CareStep,
    val reported: WashDuration? = null,
)

class WoundCareViewModel(private val saved: SavedStateHandle) : ViewModel() {
    private val state = MutableStateFlow(WoundCareState(saved["step"] ?: CareStep.WASH))
    val uiState = state.asStateFlow()

    fun next() {
        move(1)
    }

    fun back(): Boolean = move(-1)

    private fun move(offset: Int): Boolean {
        val step = CareStep.entries.getOrNull(state.value.step.ordinal + offset) ?: return false
        saved["step"] = step
        state.value = state.value.copy(step = step)
        return true
    }

    // The answer stays in this guide session. Timer progress never supplies it.
    fun report(duration: WashDuration) {
        if (state.value.step == CareStep.REPORT) {
            state.value = state.value.copy(reported = duration)
        }
    }
}
