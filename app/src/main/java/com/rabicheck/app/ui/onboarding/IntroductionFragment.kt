package com.rabicheck.app.ui.onboarding

import android.os.Bundle
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isGone
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.button.MaterialButton
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentIntroductionBinding
import com.rabicheck.app.viewmodel.onboarding.IntroductionPhase
import com.rabicheck.app.viewmodel.onboarding.IntroductionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class IntroductionFragment : Fragment(R.layout.fragment_introduction) {
    private val model by viewModels<IntroductionViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentIntroductionBinding.bind(view)
        binding.introduction.applyOnboardingInsets()
        binding.splash.root.setOnClickListener { model.advance(IntroductionPhase.SPLASH) }
        binding.introduction.setOnClickListener { model.advance(IntroductionPhase.MEET) }
        binding.meet.setOnClickListener { model.advance(IntroductionPhase.MEET) }
        binding.firstAid.setOnClickListener { openScreen(R.id.aid) }
        binding.startTour.setOnClickListener { openScreen(R.id.tour) }
        binding.welcomeArt.setOnClickListener { openScreen(R.id.tour) }
        binding.skipTour.setOnClickListener { openScreen(R.id.location) }
        val filipino = resources.configuration.locales[0].language in setOf("fil", "tl")
        binding.english.bindLanguage("en", !filipino)
        binding.filipino.bindLanguage("fil", filipino)

        var shown = model.phase.value
        binding.render(shown, animate = false)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                model.phase.collectLatest { phase ->
                    if (shown != phase) binding.render(phase, animate = true)
                    shown = phase
                    phase.timeoutMillis?.let {
                        delay(it)
                        model.advance(phase)
                    }
                }
            }
        }
    }

    private fun MaterialButton.bindLanguage(tag: String, selected: Boolean) {
        isSaveEnabled = false
        isChecked = selected
        if (selected) setIconResource(R.drawable.ic_rabi_check)
        setOnClickListener {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    private fun FragmentIntroductionBinding.render(phase: IntroductionPhase, animate: Boolean) {
        val bars = WindowCompat.getInsetsController(requireActivity().window, root)
        val isSplash = phase == IntroductionPhase.SPLASH
        if (isSplash) {
            bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            bars.show(WindowInsetsCompat.Type.systemBars())
        }

        introduction.isInvisible = isSplash
        introduction.isClickable = phase == IntroductionPhase.MEET
        if (animate && phase == IntroductionPhase.MEET) {
            splash.root.animate().alpha(0f).setDuration(200)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction { splash.root.isGone = true }
        } else {
            splash.root.isVisible = isSplash
        }
        val isWelcome = phase == IntroductionPhase.WELCOME
        welcome.isInvisible = !isWelcome
        if (animate && isWelcome && meetMascot.width > 0) {
            revealWelcome()
        } else {
            meet.isGone = isWelcome
        }
    }

    private fun FragmentIntroductionBinding.revealWelcome() {
        val scale = welcomeMascot.width.toFloat() / meetMascot.width
        val centerY = welcomeArt.top + welcomeMascot.height / 2f
        meetMascot.animate()
            .translationX((stage.width - meetMascot.width) / 2f)
            .translationY(centerY - meetMascot.top - meetMascot.height / 2f)
            .scaleX(scale).scaleY(scale).rotation(0f)
            .setInterpolator(DecelerateInterpolator())
            .setDuration(360)
        welcome.alpha = 0f
        welcome.animate().alpha(1f).setDuration(360)
        meetHint.animate().alpha(0f).setDuration(120)
        welcomeMascot.alpha = 0f
        welcomeMascot.animate().alpha(1f).setStartDelay(240).setDuration(120)
        meet.animate().alpha(0f).setStartDelay(240).setDuration(120)
            .withEndAction { meet.isGone = true }
    }
}
