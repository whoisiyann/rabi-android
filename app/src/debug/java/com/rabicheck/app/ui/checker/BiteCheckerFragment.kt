package com.rabicheck.app.ui.checker

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.addCallback
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogCheckerHelpBinding
import com.rabicheck.app.databinding.FragmentBiteCheckerBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openBiteCenterMap
import com.rabicheck.app.ui.onboarding.openRabiesSource
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.viewmodel.checker.CheckerViewModel
import com.rabicheck.app.viewmodel.checker.Step
import kotlinx.coroutines.launch

class BiteCheckerFragment : Fragment(R.layout.fragment_bite_checker) {
    private val model by viewModels<CheckerViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentBiteCheckerBinding.bind(view)
        val window = requireActivity().window
        val bars = WindowCompat.getInsetsController(window, view)
        val lightStatus = bars.isAppearanceLightStatusBars
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) { back() }
        binding.bindSheet(::close)
        with(binding.questions) {
            checkerBack.setOnClickListener { back() }
            checkerEmergency.setOnClickListener { emergency() }
            checkerAid.setOnClickListener {
                when (model.state.value.step) {
                    Step.BROKEN, Step.SURFACE -> openSkinAid()
                    else -> openScreen(R.id.checker_help)
                }
            }
        }
        binding.resultPanel.applyOnboardingInsets()
        with(binding.result) {
            resultBack.setOnClickListener { back() }
            resultHome.setOnClickListener { findNavController().popBackStack(R.id.home, false) }
            resultSource.setOnClickListener { openRabiesSource() }
            resultCenters.setOnClickListener { openBiteCenterMap() }
            resultWound.setOnClickListener { openScreen(R.id.wound_care) }
            resultEmergency.setOnClickListener { emergency() }
            checkAgain.setOnClickListener { model.restart() }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    model.state.collect { state ->
                        val asking = state.choices.isNotEmpty()
                        bars.isAppearanceLightStatusBars = !asking && lightStatus
                        binding.questionPanel.isVisible = asking
                        binding.resultPanel.isVisible = !asking
                        if (asking) {
                            binding.questions.render(state, model::choose)
                            binding.checkerSheet.scrollTo(0, 0)
                        } else {
                            binding.result.render(state)
                            binding.result.root.scrollTo(0, 0)
                        }
                    }
                } finally {
                    bars.isAppearanceLightStatusBars = lightStatus
                }
            }
        }
    }

    private fun emergency() = openScreen(R.id.quick_menu, Bundle().apply { putBoolean("openEmergency", true) })

    private fun back() {
        if (!model.back()) close()
    }

    private fun close() {
        if (isResumed && findNavController().currentDestination?.id == R.id.checker_questions) {
            findNavController().popBackStack()
        }
    }
}

private fun FragmentBiteCheckerBinding.bindSheet(close: () -> Unit) {
    checkerOutside.setOnClickListener { close() }
    questions.checkerClose.setOnClickListener { close() }
    val sheet = BottomSheetBehavior.from(checkerSheet)
    sheet.maxWidth = root.resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
    sheet.state = BottomSheetBehavior.STATE_EXPANDED
    sheet.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
        override fun onSlide(bottomSheet: View, slideOffset: Float) = Unit
        override fun onStateChanged(bottomSheet: View, newState: Int) {
            if (newState == BottomSheetBehavior.STATE_HIDDEN) close()
        }
    })
    ViewCompat.setOnApplyWindowInsetsListener(questionPanel) { panel, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        // BottomSheetBehavior positions the sheet relative to the entire coordinator height.
        panel.updateLayoutParams<FrameLayout.LayoutParams> {
            topMargin = bars.top
            bottomMargin = bars.bottom
            leftMargin = bars.left
            rightMargin = bars.right
        }
        sheetBottom.updateLayoutParams<FrameLayout.LayoutParams> {
            val available = root.resources.displayMetrics.widthPixels - bars.left - bars.right
            width = minOf(sheet.maxWidth, available)
            height = bars.bottom
        }
        val minimum = root.resources.getDimensionPixelSize(R.dimen.checker_navigation_gap)
        questions.root.updatePadding(bottom = (minimum - bars.bottom).coerceAtLeast(0))
        insets
    }
    ViewCompat.requestApplyInsets(questionPanel)
}

private fun Fragment.openSkinAid() = openScreen(R.id.aid, Bundle().apply { putBoolean("showTimer", true) })

// Before the exposure site is clear, separate the rinse guidance from skin-wound instructions.
class CheckerHelpDialog : DialogFragment(R.layout.dialog_checker_help) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogCheckerHelpBinding.bind(view)
        view.clipToOutline = true
        binding.skinAid.setOnClickListener { openSkinAid() }
        binding.centers.setOnClickListener { openBiteCenterMap() }
        binding.close.setOnClickListener { dismiss() }
    }

    override fun onStart() {
        super.onStart()
        val margin = resources.getDimensionPixelSize(R.dimen.answer_margin)
        val width = resources.displayMetrics.widthPixels - 2 * margin
        requireDialog().window?.apply {
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            setLayout(minOf(width, resources.getDimensionPixelSize(R.dimen.answer_width)), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }
}
