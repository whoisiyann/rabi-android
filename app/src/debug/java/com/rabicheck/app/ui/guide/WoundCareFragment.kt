package com.rabicheck.app.ui.guide

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.addCallback
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentWoundCareBinding
import com.rabicheck.app.databinding.ViewWoundStepBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openBiteCenterMap
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.viewmodel.guide.CareStep
import com.rabicheck.app.viewmodel.guide.WashDuration
import com.rabicheck.app.viewmodel.guide.WoundCareViewModel
import kotlinx.coroutines.launch

class WoundCareFragment : Fragment(R.layout.fragment_wound_care) {
    private val model by viewModels<WoundCareViewModel>()

    // Prepare wound care guide
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentWoundCareBinding.bind(view)
        val answers = with(binding.report) {
            mapOf(
                atLeast to WashDuration.AT_LEAST_15_MINUTES,
                under to WashDuration.UNDER_15_MINUTES,
                notYet to WashDuration.NOT_YET,
                unsure to WashDuration.UNSURE,
            )
        }
        with(binding) {
            root.applyOnboardingInsets()
            up.setOnClickListener { goBack() }
            next.setOnClickListener { model.next() }
            instructions.washTimer.setOnClickListener { openScreen(R.id.start_wound_timer) }
            instructions.duration.text = getString(R.string.wash_time, 15, 0)
            findCenter.setOnClickListener { openBiteCenterMap() }
            finishCenter.setOnClickListener { openBiteCenterMap() }
            report.banner.advice.setText(R.string.wound_end)
            ViewCompat.setAccessibilityHeading(instructions.heading, true)
            ViewCompat.setAccessibilityHeading(report.question, true)
            for ((button, duration) in answers) {
                button.setOnClickListener { model.report(duration) }
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) { goBack() }

        // Show selected wash time
        fun showAnswer(reported: WashDuration?) {
            val summary = if (reported == null) {
                R.string.wound_summary
            } else {
                R.string.wound_preview_answer
            }
            binding.report.summaryHint.setText(summary)
            for ((button, duration) in answers) {
                button.isSelected = duration == reported
                val icon = if (button.isSelected) {
                    R.drawable.ic_rabi_check_circle
                } else {
                    R.drawable.ic_rabi_chevron_right
                }
                button.setIconResource(icon)
            }
        }

        var displayedStep = model.uiState.value.step
        binding.showStep(displayedStep)
        // Watch steps while visible
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.uiState.collect { state ->
                    if (state.step != displayedStep) {
                        displayedStep = state.step
                        binding.showStep(displayedStep)
                        binding.content.revealStep()
                    }
                    if (state.step == CareStep.REPORT) {
                        showAnswer(state.reported)
                    }
                }
            }
        }
    }

    // Reveal care step
    private fun View.revealStep() {
        scrollTo(0, 0)
        alpha = 0f
        animate()
            .alpha(1f)
            .setInterpolator(DecelerateInterpolator())
            .setDuration(180)
            .start()
    }

    // Go back one step
    private fun goBack() {
        if (!model.back()) findNavController().popBackStack()
    }

    // Show current step
    private fun FragmentWoundCareBinding.showStep(step: CareStep) {
        val isReport = step == CareStep.REPORT
        val title = if (isReport) R.string.wound_next_steps else R.string.wound_title
        toolbarTitle.setText(title)
        instructions.root.isVisible = !isReport
        report.root.isVisible = isReport
        next.isVisible = !isReport
        findCenter.isVisible = !isReport
        finishCenter.isVisible = isReport
        if (isReport) {
            ViewCompat.setAccessibilityPaneTitle(content, report.question.text)
            return
        }

        val washing = step == CareStep.WASH
        val nextLabel = if (step == CareStep.DRESSING) R.string.wound_finish else R.string.wound_next
        next.setText(nextLabel)
        with(instructions) {
            this.step.text = getString(R.string.wound_step, step.ordinal + 1)
            second.setProgressColor(!washing)
            third.setProgressColor(step == CareStep.DRESSING)
            drop.isVisible = washing
            duration.isVisible = washing
            kit.isVisible = !washing
            washTimer.isVisible = washing
            when (step) {
                CareStep.WASH -> showCopy(
                    R.string.wound_wash_title, R.string.wound_wash_body, R.string.wound_wash_note,
                )
                CareStep.ANTISEPTIC -> showCopy(
                    R.string.wound_antiseptic_title, R.string.wound_antiseptic_body, R.string.wound_antiseptic_note,
                )
                CareStep.DRESSING -> showCopy(
                    R.string.wound_dressing_title, R.string.wound_dressing_body, R.string.wound_dressing_note,
                )
                CareStep.REPORT -> return
            }
            ViewCompat.setAccessibilityPaneTitle(content, heading.text)
        }
    }

    // Update progress color
    private fun View.setProgressColor(active: Boolean) {
        val color = if (active) R.color.rabi_base else R.color.rabi_track
        backgroundTintList = ColorStateList.valueOf(context.getColor(color))
    }

    // Show care instructions
    private fun ViewWoundStepBinding.showCopy(
        @StringRes title: Int,
        @StringRes text: Int,
        @StringRes reminder: Int,
    ) {
        heading.setText(title)
        body.setText(text)
        note.setText(reminder)
    }
}
