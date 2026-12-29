package com.rabicheck.app.ui.checker

import android.content.res.ColorStateList
import android.view.LayoutInflater
import androidx.annotation.DimenRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.rabicheck.app.R
import com.rabicheck.app.databinding.ItemCheckerChoiceBinding
import com.rabicheck.app.databinding.ViewCheckerQuestionsBinding
import com.rabicheck.app.databinding.ViewCheckerResultBinding
import com.rabicheck.app.viewmodel.checker.Answer
import com.rabicheck.app.viewmodel.checker.CheckerState
import com.rabicheck.app.viewmodel.checker.Step

// Show checker question
internal fun ViewCheckerQuestionsBinding.render(state: CheckerState, choose: (Answer) -> Unit) {
    when (state.step) {
        Step.ANIMAL -> heading(1, R.string.checker_animal, R.dimen.checker_animal_gap)
        Step.CONTACT -> heading(2, R.string.checker_contact, R.dimen.checker_contact_gap, R.string.checker_contact_hint)
        Step.SALIVA -> heading(2, R.string.checker_where, R.dimen.checker_saliva_gap)
        else -> {
            val hint = when (state.step) {
                Step.SURFACE -> R.string.checker_surface_hint
                Step.BROKEN -> R.string.checker_broken_hint
                Step.INTACT -> R.string.checker_intact_hint
                else -> R.string.checker_uncertain_hint
            }
            heading(3, R.string.checker_area, R.dimen.checker_area_gap, hint)
        }
    }

    choices.removeAllViews()
    val inflater = LayoutInflater.from(root.context)
    for (answer in state.choices) {
        val row = ItemCheckerChoiceBinding.inflate(inflater, choices, true)
        row.showAnswer(answer, answer == state.selection)
        row.root.setOnClickListener { choose(answer) }
    }
}

// Show question heading
private fun ViewCheckerQuestionsBinding.heading(
    step: Int,
    @StringRes title: Int,
    @DimenRes gap: Int,
    @StringRes hint: Int? = null,
) {
    val context = root.context
    progressLabel.text = context.getString(R.string.checker_step, step)

    // Choose progress color
    fun progressColor(active: Boolean): ColorStateList {
        val color = if (active) R.color.rabi_progress else R.color.rabi_track
        return ColorStateList.valueOf(context.getColor(color))
    }

    progressTwo.backgroundTintList = progressColor(step >= 2)
    progressThree.backgroundTintList = progressColor(step == 3)
    question.setText(title)
    ViewCompat.setAccessibilityHeading(question, true)
    ViewCompat.setAccessibilityPaneTitle(root, question.text)
    explanation.isVisible = hint != null
    if (hint != null) explanation.setText(hint)
    answerGap.minimumHeight = root.resources.getDimensionPixelSize(gap)
    checkerBack.setText(if (step == 1) R.string.checker_cancel else R.string.tour_back)
}

// Display answer choice
private fun ItemCheckerChoiceBinding.showAnswer(answer: Answer, selected: Boolean) {
    val (title, detail) = answer.copyResources()
    answerTitle.setText(title)
    answerDetail.isVisible = detail != null
    if (detail != null) {
        answerDetail.setText(detail)
        root.minimumHeight = root.resources.getDimensionPixelSize(R.dimen.checker_detailed_row)
    }
    if (selected) {
        root.isSelected = true
        val background = root.context.getColor(R.color.rabi_soft)
        root.backgroundTintList = ColorStateList.valueOf(background)
        indicator.setImageResource(R.drawable.ic_rabi_check_circle)
    }
    ViewCompat.setScreenReaderFocusable(root, true)
}

// Get answer labels
private fun Answer.copyResources(): Pair<Int, Int?> = when (this) {
    Answer.DOG -> R.string.checker_dog to R.string.checker_pet
    Answer.CAT -> R.string.checker_cat to R.string.checker_pet
    Answer.OTHER -> R.string.checker_other to R.string.checker_other_detail
    Answer.DEEP -> R.string.checker_deep to R.string.checker_deep_detail
    Answer.MINOR -> R.string.checker_minor to R.string.checker_minor_detail
    Answer.SALIVA -> R.string.checker_saliva to R.string.checker_saliva_detail
    Answer.NIBBLE -> R.string.checker_nibble to R.string.checker_nibble_detail
    Answer.INTACT -> R.string.checker_intact to R.string.checker_intact_detail
    Answer.WOUND -> R.string.checker_wound to null
    Answer.MUCOSAL -> R.string.checker_mucosa to null
    Answer.HEAD_NECK -> R.string.checker_head to null
    Answer.HAND_FOOT -> R.string.checker_hand to null
    Answer.ARM_LEG -> R.string.checker_arm to null
    Answer.TORSO_OTHER -> R.string.checker_torso to null
    Answer.UNKNOWN_CONTACT, Answer.UNKNOWN_SALIVA, Answer.UNKNOWN_AREA -> R.string.checker_unsure to null
}

// Display checker result
internal fun ViewCheckerResultBinding.render(state: CheckerState) {
    // Show result details
    fun show(@StringRes label: Int, @StringRes title: Int, @StringRes detail: Int) {
        resultLabel.setText(label)
        resultTitle.setText(title)
        resultDetail.setText(detail)
        ViewCompat.setAccessibilityHeading(resultTitle, true)
        ViewCompat.setAccessibilityPaneTitle(root, resultTitle.text)
    }

    val showRinse = state.step == Step.MUCOSAL
    resultWound.isVisible = !showRinse
    val advice = if (showRinse) R.string.checker_rinse else R.string.aid_care_title
    mascot.advice.setText(advice)

    // No automatic risk classification
    when (state.step) {
        Step.MUCOSAL -> show(R.string.checker_mucosa, R.string.checker_mucosa_title, R.string.checker_mucosa_note)
        Step.OTHER_ANIMAL -> show(R.string.checker_other_label, R.string.checker_other_title, R.string.checker_other_note)
        else -> show(R.string.checker_assessment_label, R.string.checker_assessment, R.string.checker_assessment_note)
    }
    ViewCompat.requestApplyInsets(root)
}
