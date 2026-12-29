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
import androidx.core.view.doOnPreDraw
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
import com.rabicheck.app.viewmodel.checker.CheckerState
import com.rabicheck.app.viewmodel.checker.CheckerViewModel
import com.rabicheck.app.viewmodel.checker.Step
import kotlinx.coroutines.launch

private const val CHECKER = "biteChecker"
private const val HELP = "checkerHelp"

// Open bite checker
internal fun Fragment.openBiteChecker() {
    if (!isResumed) return
    val dialogs = childFragmentManager
    if (dialogs.isStateSaved) return
    if (dialogs.findFragmentByTag(CHECKER) != null) return

    // Keep previous screen intact
    BiteCheckerFragment().showNow(dialogs, CHECKER)
}

class BiteCheckerFragment : DialogFragment(R.layout.fragment_bite_checker) {
    private val model by viewModels<CheckerViewModel>()

    // Choose checker theme
    override fun getTheme() = R.style.Theme_Rabi_QuickOverlay

    // Prepare checker window
    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        val host = requireActivity().window
        val hostBars = WindowCompat.getInsetsController(host, host.decorView)
        val dialogBars = WindowCompat.getInsetsController(window, requireView())
        dialogBars.isAppearanceLightStatusBars = hostBars.isAppearanceLightStatusBars
        dialogBars.isAppearanceLightNavigationBars = hostBars.isAppearanceLightNavigationBars
        ViewCompat.requestApplyInsets(requireView())
    }

    // Connect checker controls
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentBiteCheckerBinding.bind(view)
        val sheet = binding.bindSheet(
            animateIn = savedInstanceState == null,
            onHidden = ::dismissAllowingStateLoss,
        )

        // Go back or close
        fun back() {
            if (!model.back()) {
                sheet.state = BottomSheetBehavior.STATE_HIDDEN
            }
        }

        requireComponentDialog().onBackPressedDispatcher.addCallback(viewLifecycleOwner) { back() }
        with(binding.questions) {
            checkerBack.setOnClickListener { back() }
            checkerEmergency.setOnClickListener { emergency() }
            checkerAid.setOnClickListener { showFirstAid() }
        }
        binding.resultPanel.applyOnboardingInsets()
        with(binding.result) {
            resultBack.setOnClickListener { back() }
            resultHome.setOnClickListener {
                dismiss()
                findNavController().popBackStack(R.id.home, false)
            }
            resultSource.setOnClickListener { openRabiesSource() }
            resultCenters.setOnClickListener { openBiteCenterMap() }
            resultWound.setOnClickListener { openScreen(R.id.wound_care) }
            resultEmergency.setOnClickListener { emergency() }
            checkAgain.setOnClickListener { model.restart() }
        }
        // Watch answers while visible
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { state -> binding.showStep(state) }
            }
        }
    }

    // Show question or result
    private fun FragmentBiteCheckerBinding.showStep(state: CheckerState) {
        val asking = state.choices.isNotEmpty()
        checkerOutside.isVisible = asking
        questionPanel.isVisible = asking
        resultPanel.isVisible = !asking
        if (asking) {
            questions.render(state, model::choose)
            questionScroll.scrollTo(0, 0)
        } else {
            result.render(state)
            result.root.scrollTo(0, 0)
        }
    }

    // Show first aid
    private fun showFirstAid() {
        val step = model.state.value.step
        if (step == Step.BROKEN || step == Step.SURFACE) {
            openSkinAid()
        } else if (childFragmentManager.findFragmentByTag(HELP) == null) {
            CheckerHelpDialog().showNow(childFragmentManager, HELP)
        }
    }

    // Open emergency help
    private fun emergency() {
        val options = Bundle()
        options.putBoolean("openEmergency", true)
        openScreen(R.id.quick_menu, options)
    }
}

// Prepare question panel
private fun FragmentBiteCheckerBinding.bindSheet(animateIn: Boolean, onHidden: () -> Unit): BottomSheetBehavior<*> {
    val sheet = BottomSheetBehavior.from(checkerSheet)
    sheet.maxWidth = root.resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
    checkerOutside.setOnClickListener { sheet.state = BottomSheetBehavior.STATE_HIDDEN }
    questions.checkerClose.setOnClickListener { sheet.state = BottomSheetBehavior.STATE_HIDDEN }
    if (animateIn) {
        checkerOutside.alpha = 0f
        sheet.state = BottomSheetBehavior.STATE_HIDDEN
        checkerSheet.doOnPreDraw { sheet.state = BottomSheetBehavior.STATE_EXPANDED }
    } else {
        sheet.state = BottomSheetBehavior.STATE_EXPANDED
    }
    sheet.addBottomSheetCallback(object : BottomSheetBehavior.BottomSheetCallback() {
        // Fade panel background
        override fun onSlide(bottomSheet: View, slideOffset: Float) {
            // Use visible height
            val visibleHeight = questionPanel.height - bottomSheet.top
            val visibleFraction = visibleHeight.toFloat() / bottomSheet.height
            checkerOutside.alpha = visibleFraction.coerceIn(0f, 1f)
        }

        // Handle panel changes
        override fun onStateChanged(bottomSheet: View, newState: Int) {
            if (newState == BottomSheetBehavior.STATE_EXPANDED) checkerOutside.alpha = 1f
            if (newState == BottomSheetBehavior.STATE_HIDDEN) onHidden()
        }
    })
    ViewCompat.setOnApplyWindowInsetsListener(questionPanel) { panel, insets ->
        val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        val bars = insets.getInsets(edges)
        panel.updateLayoutParams<FrameLayout.LayoutParams> {
            topMargin = bars.top
            leftMargin = bars.left
            rightMargin = bars.right
        }
        // Keep questions above navigation
        checkerSheet.updatePadding(bottom = bars.bottom)
        val minimum = root.resources.getDimensionPixelSize(R.dimen.checker_navigation_gap)
        questions.root.updatePadding(bottom = (minimum - bars.bottom).coerceAtLeast(0))
        insets
    }
    ViewCompat.requestApplyInsets(questionPanel)
    return sheet
}

// Open skin wound help
private fun Fragment.openSkinAid() {
    val options = Bundle()
    options.putBoolean("showTimer", true)
    openScreen(R.id.aid, options)
}

// Separate rinsing from washing
class CheckerHelpDialog : DialogFragment(R.layout.dialog_checker_help) {
    // Connect help buttons
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogCheckerHelpBinding.bind(view)
        view.clipToOutline = true
        binding.skinAid.setOnClickListener {
            openSkinAid()
            dismiss()
        }
        binding.centers.setOnClickListener { openBiteCenterMap() }
        binding.close.setOnClickListener { dismiss() }
    }

    // Size help dialog
    override fun onStart() {
        super.onStart()
        val margin = resources.getDimensionPixelSize(R.dimen.answer_margin)
        val width = resources.displayMetrics.widthPixels - 2 * margin
        val window = requireDialog().window
        if (window != null) {
            window.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            val maxWidth = resources.getDimensionPixelSize(R.dimen.answer_width)
            window.setLayout(minOf(width, maxWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }
}
