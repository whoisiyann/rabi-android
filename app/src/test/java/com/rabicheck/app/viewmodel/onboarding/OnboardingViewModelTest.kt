package com.rabicheck.app.viewmodel.onboarding

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingViewModelTest {
    @Test
    fun staleTimeoutCannotSkipMeetOrRestartWelcome() {
        val saved = SavedStateHandle()
        val intro = IntroductionViewModel(saved)
        assertEquals(1_050L, intro.phase.value.timeoutMillis)
        intro.advance(IntroductionPhase.SPLASH)
        intro.advance(IntroductionPhase.SPLASH)
        assertEquals(IntroductionPhase.MEET, intro.phase.value)
        assertNull(intro.phase.value.timeoutMillis)
        assertEquals(IntroductionPhase.MEET, IntroductionViewModel(saved).phase.value)
        intro.advance(IntroductionPhase.MEET)
        intro.advance(IntroductionPhase.MEET)
        assertEquals(IntroductionPhase.WELCOME, IntroductionViewModel(saved).phase.value)
    }

    @Test
    fun backAndFinishStayWithinTheFourSteps() {
        val saved = SavedStateHandle()
        val tour = TourViewModel(saved)
        assertFalse(tour.back())
        for (step in listOf(TourStep.FIND, TourStep.SHARE, TourStep.QUICK_ACTIONS)) {
            assertTrue(tour.next())
            assertEquals(step, tour.step.value)
        }
        assertFalse(tour.next())
        val restored = TourViewModel(saved)
        assertEquals(TourStep.QUICK_ACTIONS, restored.step.value)
        assertTrue(restored.back())
        assertEquals(TourStep.SHARE, restored.step.value)
    }
}
