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

    // Advance one step
    fun next() {
        move(1)
    }

    // Return one step
    fun back(): Boolean = move(-1)

    // Change guide step
    private fun move(offset: Int): Boolean {
        val targetIndex = state.value.step.ordinal + offset
        val step = CareStep.entries.getOrNull(targetIndex) ?: return false
        saved["step"] = step
        state.value = state.value.copy(step = step)
        return true
    }

    // Use manual answers only
    fun report(duration: WashDuration) {
        if (state.value.step == CareStep.REPORT) {
            // Current session only
            state.value = state.value.copy(reported = duration)
        }
    }
}
