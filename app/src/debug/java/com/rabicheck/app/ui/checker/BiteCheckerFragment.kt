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
import com.rabicheck.app.viewmodel.checker.CheckerViewModel
import com.rabicheck.app.viewmodel.checker.Step
import kotlinx.coroutines.launch

private const val CHECKER = "biteChecker"
private const val HELP = "checkerHelp"

// Keep the launching screen attached, including its scroll position and loaded content.
internal fun Fragment.openBiteChecker() {
    if (isResumed && !childFragmentManager.isStateSaved && childFragmentManager.findFragmentByTag(CHECKER) == null) {
        BiteCheckerFragment().showNow(childFragmentManager, CHECKER)
    }
}

class BiteCheckerFragment : DialogFragment(R.layout.fragment_bite_checker) {
    private val model by viewModels<CheckerViewModel>()

    override fun getTheme() = R.style.Theme_Rabi_QuickOverlay

    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        val host = requireActivity().window
        val bars = WindowCompat.getInsetsController(host, host.decorView)
        WindowCompat.getInsetsController(window, requireView()).apply {
            isAppearanceLightStatusBars = bars.isAppearanceLightStatusBars
            isAppearanceLightNavigationBars = bars.isAppearanceLightNavigationBars
        }
        ViewCompat.requestApplyInsets(requireView())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentBiteCheckerBinding.bind(view)
        val sheet = binding.bindSheet(animateIn = savedInstanceState == null, onHidden = ::dismissAllowingStateLoss)
        fun back() {
            if (!model.back()) sheet.state = BottomSheetBehavior.STATE_HIDDEN
        }
        requireComponentDialog().onBackPressedDispatcher.addCallback(viewLifecycleOwner) { back() }
        with(binding.questions) {
            checkerBack.setOnClickListener { back() }
            checkerEmergency.setOnClickListener { emergency() }
            checkerAid.setOnClickListener {
                when (model.state.value.step) {
                    Step.BROKEN, Step.SURFACE -> openSkinAid()
                    else -> if (childFragmentManager.findFragmentByTag(HELP) == null) {
                        CheckerHelpDialog().showNow(childFragmentManager, HELP)
                    }
                }
            }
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
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { state ->
                    val asking = state.choices.isNotEmpty()
                    binding.checkerOutside.isVisible = asking
                    binding.questionPanel.isVisible = asking
                    binding.resultPanel.isVisible = !asking
                    if (asking) {
                        binding.questions.render(state, model::choose)
                        binding.questionScroll.scrollTo(0, 0)
                    } else {
                        binding.result.render(state)
                        binding.result.root.scrollTo(0, 0)
                    }
                }
            }
        }
    }

    private fun emergency() = openScreen(R.id.quick_menu, Bundle().apply { putBoolean("openEmergency", true) })
}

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
        override fun onSlide(bottomSheet: View, slideOffset: Float) {
            // Material's slideOffset is relative to the collapsed peek height, which varies by device.
            val visibleHeight = questionPanel.height - bottomSheet.top
            checkerOutside.alpha = (visibleHeight.toFloat() / bottomSheet.height).coerceIn(0f, 1f)
        }

        override fun onStateChanged(bottomSheet: View, newState: Int) {
            if (newState == BottomSheetBehavior.STATE_EXPANDED) checkerOutside.alpha = 1f
            if (newState == BottomSheetBehavior.STATE_HIDDEN) onHidden()
        }
    })
    ViewCompat.setOnApplyWindowInsetsListener(questionPanel) { panel, insets ->
        val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
        panel.updateLayoutParams<FrameLayout.LayoutParams> {
            topMargin = bars.top
            leftMargin = bars.left
            rightMargin = bars.right
        }
        // Keep the scroll viewport above system navigation while the surface slides under it.
        checkerSheet.updatePadding(bottom = bars.bottom)
        val minimum = root.resources.getDimensionPixelSize(R.dimen.checker_navigation_gap)
        questions.root.updatePadding(bottom = (minimum - bars.bottom).coerceAtLeast(0))
        insets
    }
    ViewCompat.requestApplyInsets(questionPanel)
    return sheet
}

private fun Fragment.openSkinAid() = openScreen(R.id.aid, Bundle().apply { putBoolean("showTimer", true) })

// Before the exposure site is clear, separate the rinse guidance from skin-wound instructions.
class CheckerHelpDialog : DialogFragment(R.layout.dialog_checker_help) {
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
