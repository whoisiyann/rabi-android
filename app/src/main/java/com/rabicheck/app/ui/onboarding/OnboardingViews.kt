package com.rabicheck.app.ui.onboarding

import android.os.Bundle
import android.view.View
import androidx.annotation.DimenRes
import androidx.annotation.IdRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.rabicheck.app.R

// Adjust screen spacing
internal fun View.applyOnboardingInsets(
    @DimenRes minBottomInset: Int = R.dimen.onboarding_bottom_inset,
) {
    val top = resources.getDimensionPixelSize(R.dimen.onboarding_top_inset)
    val bottom = resources.getDimensionPixelSize(minBottomInset)
    val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
    ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
        val bars = insets.getInsetsIgnoringVisibility(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
        )
        val screenWidth = view.resources.displayMetrics.widthPixels
        val margin = (screenWidth - maxWidth) / 2
        view.updatePadding(
            left = maxOf(bars.left, margin),
            top = maxOf(bars.top, top),
            right = maxOf(bars.right, margin),
            bottom = maxOf(bars.bottom, bottom),
        )
        insets
    }
    ViewCompat.requestApplyInsets(this)
}

// Open next screen
internal fun Fragment.openScreen(@IdRes destination: Int, args: Bundle? = null) {
    val controller = findNavController()
    val entry = controller.currentBackStackEntry ?: return
    if (!isResumed || entry.lifecycle.currentState != Lifecycle.State.RESUMED) return

    val options = navOptions {
        if (destination == R.id.home) {
            popUpTo(R.id.intro) { inclusive = true }
        }
        anim {
            enter = R.anim.onboarding_in
            exit = R.anim.onboarding_out
            popEnter = R.anim.onboarding_in
            popExit = R.anim.onboarding_out
        }
    }
    controller.navigate(destination, args, options)
}
