package com.rabicheck.app.viewmodel.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

enum class TourStep { CHECK, FIND, SHARE, QUICK_ACTIONS }

class TourViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    val step = savedState.getStateFlow("step", TourStep.CHECK)

    // Next tour step
    fun next() = move(1)

    // Previous tour step
    fun back() = move(-1)

    // Change tour step
    private fun move(offset: Int): Boolean {
        val targetIndex = step.value.ordinal + offset
        val target = TourStep.entries.getOrNull(targetIndex) ?: return false
        savedState["step"] = target
        return true
    }
}
