package com.rabicheck.app.ui.centers

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator

internal const val FIX_MILLIS = 160L
internal const val CAMERA_MILLIS = 320

// Slide in from the bottom
internal fun View.revealClinic(offsetDp: Int = 24, fromAlpha: Float = 0f) {
    animate().cancel()
    if (!ValueAnimator.areAnimatorsEnabled()) {
        alpha = 1f
        translationY = 0f
        return
    }
    alpha = fromAlpha
    translationY = offsetDp * resources.displayMetrics.density
    animate().alpha(1f).translationY(0f).setDuration(230)
        .setInterpolator(DecelerateInterpolator(1.5f)).start()
}

// Scale around the pin tip
internal fun View.highlightClinic(target: Int) {
    if (!ValueAnimator.areAnimatorsEnabled()) return
    pivotX = target / 2f
    pivotY = target * 44f / 48
    scaleX = 0.66f
    scaleY = 0.66f
    animate().scaleX(1f).scaleY(1f).setDuration(260)
        .setInterpolator(OvershootInterpolator(1.2f)).start()
}
