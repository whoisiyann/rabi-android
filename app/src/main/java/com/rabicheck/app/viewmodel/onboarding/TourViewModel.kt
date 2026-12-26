package com.rabicheck.app.viewmodel.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

enum class TourStep { CHECK, FIND, SHARE, QUICK_ACTIONS }

class TourViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    val step = savedState.getStateFlow("step", TourStep.CHECK)

    fun next() = move(1)

    fun back() = move(-1)

    private fun move(offset: Int): Boolean {
        val target = TourStep.entries.getOrNull(step.value.ordinal + offset) ?: return false
        savedState["step"] = target
        return true
    }
}
