package com.rabicheck.app.viewmodel.checker

import com.rabicheck.app.viewmodel.checker.Answer.*
import org.junit.Assert.*
import org.junit.Test

class CheckerViewModelTest {
    private val model = CheckerViewModel()
    private val state get() = model.state.value

    private fun answer(vararg answers: Answer) = answers.forEach(model::choose)

    @Test fun threeQuestionsKeepEveryContactAndAreaDistinct() {
        for ((contact, branch) in mapOf(
            DEEP to Step.BROKEN, MINOR to Step.SURFACE, NIBBLE to Step.SURFACE, UNKNOWN_CONTACT to Step.UNCERTAIN,
        )) {
            for (area in listOf(HEAD_NECK, HAND_FOOT, ARM_LEG, TORSO_OTHER, UNKNOWN_AREA)) {
                model.restart()
                answer(DOG, contact)
                assertEquals(branch, state.step)
                answer(area)
                assertEquals(Step.ASSESSMENT, state.step)
                assertEquals(contact, state.contact)
                assertEquals(area, state.area)
                assertTrue(model.back())
                assertEquals(branch, state.step)
                assertEquals(area, state.selection)
            }
        }
    }

    @Test fun salivaKeepsStepTwoAndBackVisitsClarification() {
        answer(CAT, SALIVA)
        assertEquals(Step.SALIVA, state.step)
        for ((choice, step) in mapOf(INTACT to Step.INTACT, WOUND to Step.BROKEN, UNKNOWN_SALIVA to Step.UNCERTAIN)) {
            answer(choice)
            assertEquals(step, state.step)
            assertNull(state.area)
            answer(ARM_LEG)
            assertTrue(model.back())
            assertTrue(model.back())
            assertEquals(Step.SALIVA, state.step)
            assertEquals(choice, state.selection)
        }
        answer(MUCOSAL)
        assertEquals(Step.MUCOSAL, state.step)
        assertNull(state.area)
        assertTrue(model.back())
        assertEquals(Step.SALIVA, state.step)
    }

    @Test fun otherAnimalSkipsAllRemainingQuestions() {
        answer(OTHER)
        assertEquals(Step.OTHER_ANIMAL, state.step)
        assertTrue(state.choices.isEmpty())
        assertTrue(model.back())
        assertEquals(OTHER, state.selection)
        assertFalse(model.back())
        model.restart()
        assertEquals(CheckerState(), state)
    }

    @Test fun changingEachParentDropsOnlyDependentAnswers() {
        answer(CAT, SALIVA, WOUND, HAND_FOOT)
        repeat(3) { assertTrue(model.back()) }
        assertEquals(SALIVA, state.selection)
        answer(SALIVA)
        assertEquals(WOUND, state.selection)
        answer(WOUND)
        assertEquals(HAND_FOOT, state.selection)
        repeat(2) { model.back() }
        answer(MINOR)
        assertNull(state.saliva)
        assertNull(state.area)
        answer(UNKNOWN_AREA)
        repeat(3) { model.back() }
        answer(DOG)
        assertEquals(CheckerState(step = Step.CONTACT, animal = DOG), state)
    }

    @Test fun unrelatedOrRepeatedTapsCannotAdvanceAnotherQuestion() {
        answer(MUCOSAL, DEEP, HEAD_NECK)
        assertEquals(CheckerState(), state)
        answer(DOG, DOG)
        assertEquals(Step.CONTACT, state.step)
        answer(SALIVA, SALIVA, UNKNOWN_CONTACT)
        assertEquals(Step.SALIVA, state.step)
        answer(MUCOSAL, UNKNOWN_AREA)
        assertEquals(Step.MUCOSAL, state.step)
    }
}
