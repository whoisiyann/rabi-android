package com.rabicheck.app.ui.onboarding

import android.content.res.Configuration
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
import com.rabicheck.app.data.repository.OnboardingPreferences
import com.rabicheck.app.databinding.FragmentIntroductionBinding
import com.rabicheck.app.viewmodel.onboarding.IntroductionPhase
import com.rabicheck.app.viewmodel.onboarding.IntroductionViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class IntroductionFragment : Fragment(R.layout.fragment_introduction) {
    private val model by viewModels<IntroductionViewModel>()

    // Prepare introduction screens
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
        binding.english.bindLanguage("en")
        binding.filipino.bindLanguage("fil")
        binding.renderLanguage()

        val preferences = OnboardingPreferences(requireContext())
        var shown = model.phase.value
        binding.render(shown, animate = false)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                model.phase.collectLatest { phase ->
                    if (phase == IntroductionPhase.MEET && preferences.completed) {
                        openScreen(R.id.home)
                        return@collectLatest
                    }
                    if (shown != phase) binding.render(phase, animate = true)
                    shown = phase
                    val timeout = phase.timeoutMillis
                    if (timeout != null) {
                        delay(timeout)
                        model.advance(phase)
                    }
                }
            }
        }
    }

    // Refresh translated text
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val currentView = view ?: return
        val binding = FragmentIntroductionBinding.bind(currentView)
        if (binding.welcomeTitle.text == getString(R.string.welcome_title)) return
        binding.renderLanguage()
        if (binding.welcome.isVisible) {
            with(binding) {
                val translatedViews = listOf(firstAid, welcomeTitle, welcomeBody, startTour, skipTour)
                for (item in translatedViews) {
                    item.alpha = 0.65f
                    item.animate().alpha(1f).setDuration(180)
                }
            }
        }
    }

    // Connect language button
    private fun MaterialButton.bindLanguage(tag: String) {
        isSaveEnabled = false
        setOnClickListener {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    // Show selected language
    private fun FragmentIntroductionBinding.renderLanguage() {
        val language = resources.configuration.locales[0].language
        val isFilipino = language == "fil" || language == "tl"
        english.showSelection(!isFilipino)
        filipino.showSelection(isFilipino)
        firstAid.setText(R.string.aid_shortcut)
        meetHint.setText(R.string.meet_hint)
        meet.contentDescription = meetHint.text
        welcomeTitle.setText(R.string.welcome_title)
        welcomeBody.setText(R.string.welcome_body)
        startTour.setText(R.string.start_tour)
        skipTour.setText(R.string.skip_tour)
    }

    // Mark selected language
    private fun MaterialButton.showSelection(selected: Boolean) {
        isChecked = selected
        setIconResource(if (selected) R.drawable.ic_rabi_check else 0)
    }

    // Show introduction stage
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
        splash.root.isClickable = isSplash
        if (animate && phase == IntroductionPhase.MEET) {
            splash.root.animate()
                .alpha(0f)
                .setDuration(200)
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

    // Reveal welcome screen
    private fun FragmentIntroductionBinding.revealWelcome() {
        val scale = welcomeMascot.width.toFloat() / meetMascot.width
        val centerY = welcomeArt.top + welcomeMascot.height / 2f
        meetMascot.animate()
            .translationX((stage.width - meetMascot.width) / 2f)
            .translationY(centerY - meetMascot.top - meetMascot.height / 2f)
            .scaleX(scale)
            .scaleY(scale)
            .rotation(0f)
            .setInterpolator(DecelerateInterpolator())
            .setDuration(360)
        welcome.alpha = 0f
        welcome.animate().alpha(1f).setDuration(360)
        meetHint.animate().alpha(0f).setDuration(120)
        welcomeMascot.alpha = 0f
        welcomeMascot.animate()
            .alpha(1f)
            .setStartDelay(240)
            .setDuration(120)
        meet.animate()
            .alpha(0f)
            .setStartDelay(240)
            .setDuration(120)
            .withEndAction { meet.isGone = true }
    }
}
