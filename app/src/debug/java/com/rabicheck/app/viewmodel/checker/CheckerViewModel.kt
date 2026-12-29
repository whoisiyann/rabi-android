package com.rabicheck.app.viewmodel.checker

import androidx.lifecycle.ViewModel
import com.rabicheck.app.viewmodel.checker.Answer.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class Answer {
    DOG, CAT, OTHER,
    DEEP, MINOR, SALIVA, NIBBLE, UNKNOWN_CONTACT,
    INTACT, WOUND, MUCOSAL, UNKNOWN_SALIVA,
    HEAD_NECK, HAND_FOOT, ARM_LEG, TORSO_OTHER, UNKNOWN_AREA,
}

internal enum class Step {
    ANIMAL, CONTACT, SALIVA,
    SURFACE, BROKEN, INTACT, UNCERTAIN,
    ASSESSMENT, OTHER_ANIMAL, MUCOSAL,
}

internal data class CheckerState(
    val step: Step = Step.ANIMAL,
    val animal: Answer? = null,
    val contact: Answer? = null,
    val saliva: Answer? = null,
    val area: Answer? = null,
) {
    val choices: List<Answer>
        // Get available answers
        get() = when (step) {
            Step.ANIMAL -> listOf(DOG, CAT, OTHER)
            Step.CONTACT -> listOf(DEEP, MINOR, SALIVA, NIBBLE, UNKNOWN_CONTACT)
            Step.SALIVA -> listOf(INTACT, WOUND, MUCOSAL, UNKNOWN_SALIVA)
            Step.SURFACE, Step.BROKEN, Step.INTACT, Step.UNCERTAIN ->
                listOf(HEAD_NECK, HAND_FOOT, ARM_LEG, TORSO_OTHER, UNKNOWN_AREA)
            Step.OTHER_ANIMAL, Step.MUCOSAL, Step.ASSESSMENT -> emptyList()
        }

    val selection: Answer?
        // Get selected answer
        get() = when (step) {
            Step.ANIMAL -> animal
            Step.CONTACT -> contact
            Step.SALIVA -> saliva
            Step.SURFACE, Step.BROKEN, Step.INTACT, Step.UNCERTAIN -> area
            else -> null
        }

    // Choose body area question
    private fun areaQuestion(): Step {
        val contactAnswer = if (contact == SALIVA) saliva else contact
        // No exposure category
        return when (contactAnswer) {
            MINOR, NIBBLE -> Step.SURFACE
            DEEP, WOUND -> Step.BROKEN
            INTACT -> Step.INTACT
            else -> Step.UNCERTAIN
        }
    }

    // Choose next step
    fun next(answer: Answer): CheckerState {
        if (answer !in choices) return this
        val sameAnswer = selection == answer
        return when (step) {
            Step.ANIMAL -> {
                val draft = if (sameAnswer) this else CheckerState(animal = answer)
                val nextStep = if (answer == OTHER) Step.OTHER_ANIMAL else Step.CONTACT
                draft.copy(step = nextStep)
            }
            Step.CONTACT -> {
                val draft = if (sameAnswer) {
                    this
                } else {
                    copy(contact = answer, saliva = null, area = null)
                }
                val nextStep = if (answer == SALIVA) Step.SALIVA else draft.areaQuestion()
                draft.copy(step = nextStep)
            }
            Step.SALIVA -> {
                val draft = if (sameAnswer) this else copy(saliva = answer, area = null)
                val nextStep = if (answer == MUCOSAL) Step.MUCOSAL else draft.areaQuestion()
                draft.copy(step = nextStep)
            }
            Step.SURFACE, Step.BROKEN, Step.INTACT, Step.UNCERTAIN ->
                copy(step = Step.ASSESSMENT, area = answer)
            else -> this
        }
    }

    // Find previous question
    fun previous(): Step? = when (step) {
        Step.ANIMAL -> null
        Step.OTHER_ANIMAL, Step.CONTACT -> Step.ANIMAL
        Step.SALIVA -> Step.CONTACT
        Step.MUCOSAL -> Step.SALIVA
        Step.SURFACE, Step.BROKEN, Step.INTACT, Step.UNCERTAIN ->
            if (contact == SALIVA) Step.SALIVA else Step.CONTACT
        Step.ASSESSMENT -> areaQuestion()
    }
}

internal class CheckerViewModel : ViewModel() {
    private val draft = MutableStateFlow(CheckerState())
    val state = draft.asStateFlow()

    // Apply selected answer
    fun choose(answer: Answer) {
        draft.value = draft.value.next(answer)
    }

    // Return to previous question
    fun back(): Boolean {
        val previousStep = draft.value.previous() ?: return false
        draft.value = draft.value.copy(step = previousStep)
        return true
    }

    // Clear all answers
    fun restart() {
        draft.value = CheckerState()
    }
}
