package com.rabicheck.app.ui.guide

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import com.rabicheck.app.BuildConfig
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentGuideBinding
import com.rabicheck.app.databinding.ViewGuideRowBinding
import com.rabicheck.app.ui.home.bindHomeNavigation
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openScreen

class GuideFragment : Fragment(R.layout.fragment_guide) {
    // Prepare guide screen
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentGuideBinding.bind(view)
        with(binding) {
            root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
            bindHomeNavigation(bottomNavigation, content, R.id.guide)
            ViewCompat.setAccessibilityHeading(guideHeading, true)
            wound.bind(
                R.string.guide_wound, R.string.guide_wound_detail,
                R.drawable.ic_rabi_droplet, R.color.rabi_ice, R.color.rabi_blue,
            ) { openScreen(R.id.wound_care) }

            posts.bind(
                R.string.guide_posts, R.string.guide_posts_detail,
                R.drawable.ic_rabi_shield, R.color.rabi_ice, R.color.rabi_brown,
            ) { openScreen(R.id.health_posts) }
            bindTopics()
        }
    }

    // Connect guide topics
    private fun FragmentGuideBinding.bindTopics() {
        dos.bind(
            R.string.guide_dos, R.string.guide_dos_detail,
            R.drawable.ic_rabi_check_circle, R.color.rabi_mint, R.color.rabi_green,
        ) { openGuideTopic("ADVICE") }
        myths.bind(
            R.string.guide_myths, R.string.guide_myths_detail,
            R.drawable.ic_rabi_message, R.color.rabi_butter, R.color.rabi_ochre,
        ) { openGuideTopic("MYTHS") }
        if (!BuildConfig.DEBUG) return
        observation.root.isVisible = true
        review.isVisible = true
        observation.title.setText(R.string.guide_observation)
        observation.detail.setText(R.string.guide_observation_detail)
        observation.icon.isVisible = false
        observation.calendar.isVisible = true
        observation.root.setOnClickListener { unavailable() }
    }

    // Show unavailable notice
    private fun FragmentGuideBinding.unavailable() {
        Snackbar.make(root, R.string.guide_unavailable, Snackbar.LENGTH_LONG)
            .setAnchorView(bottomNavigation.root)
            .setAction(R.string.aid_heading) { openScreen(R.id.guide_first_aid) }
            .show()
    }

    // Display guide option
    private fun ViewGuideRowBinding.bind(
        @StringRes label: Int,
        @StringRes caption: Int,
        @DrawableRes image: Int,
        @ColorRes fill: Int,
        @ColorRes tint: Int,
        onClick: () -> Unit,
    ) {
        title.setText(label)
        detail.setText(caption)
        val badgeColor = root.context.getColor(fill)
        badge.backgroundTintList = ColorStateList.valueOf(badgeColor)
        icon.setImageResource(image)
        val iconColor = root.context.getColor(tint)
        icon.imageTintList = ColorStateList.valueOf(iconColor)
        root.setOnClickListener { onClick() }
    }
}
