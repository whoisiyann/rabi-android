package com.rabicheck.app.viewmodel.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

enum class IntroductionPhase(val timeoutMillis: Long?) {
    SPLASH(1_050),
    MEET(null),
    WELCOME(null),
}

class IntroductionViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    val phase = savedState.getStateFlow("phase", IntroductionPhase.SPLASH)

    // Show next introduction screen
    fun advance(from: IntroductionPhase) {
        if (phase.value != from) return
        savedState["phase"] = when (from) {
            IntroductionPhase.SPLASH -> IntroductionPhase.MEET
            IntroductionPhase.MEET -> IntroductionPhase.WELCOME
            IntroductionPhase.WELCOME -> return
        }
    }
}
