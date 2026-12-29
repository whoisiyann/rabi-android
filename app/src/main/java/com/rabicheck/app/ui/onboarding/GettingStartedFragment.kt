package com.rabicheck.app.ui.onboarding

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.google.android.material.snackbar.Snackbar
import com.rabicheck.app.R
import com.rabicheck.app.data.repository.OnboardingPreferences
import com.rabicheck.app.databinding.FragmentGettingStartedBinding
import com.rabicheck.app.databinding.ViewGettingStartedShortcutBinding

class GettingStartedFragment : Fragment(R.layout.fragment_getting_started) {
    // Prepare setup shortcuts
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentGettingStartedBinding.bind(view)
        binding.root.applyOnboardingInsets()
        binding.changeLanguage.setOnClickListener {
            findNavController().popBackStack(R.id.intro, false)
        }
        binding.aidShortcut.bindShortcut(
            R.string.aid_shortcut, R.string.getting_started_aid_body,
            R.drawable.ic_rabi_plus_circle, R.color.rabi_soft, R.color.rabi_brown,
        ) { openScreen(R.id.aid) }
        binding.centerShortcut.bindShortcut(
            R.string.tour_find_title, R.string.getting_started_center_body,
            R.drawable.ic_rabi_location, R.color.rabi_mint, R.color.rabi_green,
        ) { showPending(R.string.tour_find_title) }
        binding.guideShortcut.bindShortcut(
            R.string.getting_started_guide, R.string.getting_started_guide_body,
            R.drawable.ic_rabi_open_book, R.color.rabi_ice, R.color.rabi_ink,
        ) { showPending(R.string.getting_started_guide) }
        binding.replayTour.setOnClickListener {
            val controller = findNavController()
            val options = navOptions {
                popUpTo(R.id.intro) { inclusive = true }
                anim {
                    enter = R.anim.onboarding_in
                    exit = R.anim.onboarding_out
                }
            }
            controller.navigate(R.id.intro, null, options)
        }
        binding.goHome.setOnClickListener {
            OnboardingPreferences(requireContext()).completed = true
            openScreen(R.id.home)
        }
    }

    // Display shortcut details
    private fun ViewGettingStartedShortcutBinding.bindShortcut(
        @StringRes label: Int,
        @StringRes detail: Int,
        @DrawableRes image: Int,
        @ColorRes background: Int,
        @ColorRes tint: Int,
        onClick: () -> Unit,
    ) {
        title.setText(label)
        description.setText(detail)
        icon.setImageResource(image)
        icon.backgroundTintList = ColorStateList.valueOf(requireContext().getColor(background))
        icon.imageTintList = ColorStateList.valueOf(requireContext().getColor(tint))
        root.setOnClickListener { onClick() }
    }

    // Show unavailable notice
    private fun showPending(@StringRes name: Int) {
        val feature = getString(name)
        val message = getString(R.string.getting_started_pending, feature)
        Snackbar.make(requireView(), message, Snackbar.LENGTH_SHORT).show()
    }
}
