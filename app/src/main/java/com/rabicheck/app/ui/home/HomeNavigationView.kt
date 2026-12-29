package com.rabicheck.app.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.annotation.IdRes
import androidx.annotation.RequiresApi
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.graphics.withSave
import androidx.core.view.doOnLayout
import androidx.core.view.forEach
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import androidx.recyclerview.widget.RecyclerView
import com.rabicheck.app.R
import com.rabicheck.app.databinding.ViewHomeNavigationBinding
import com.rabicheck.app.ui.onboarding.openScreen

// Connect navigation buttons
internal fun Fragment.bindHomeNavigation(
    navigation: ViewHomeNavigationBinding,
    content: ViewGroup,
    @IdRes destination: Int,
) = with(navigation) {
    root.attachTo(content)
    homeTab.isSelected = destination == R.id.home
    guideTab.isSelected = destination == R.id.guide || destination == R.id.health_posts
    centersTab.isSelected = destination == R.id.centers
    centersTab.setOnClickListener { tab ->
        if (tab.isSelected) {
            if (content is RecyclerView) content.scrollToPosition(0)
        } else {
            openScreen(R.id.centers)
        }
    }
    homeTab.setOnClickListener { tab ->
        if (tab.isSelected) {
            if (content is NestedScrollView) content.smoothScrollTo(0, 0)
        } else {
            findNavController().popBackStack(R.id.home, false)
        }
    }
    guideTab.setOnClickListener {
        when (destination) {
            R.id.guide -> (content as? NestedScrollView)?.smoothScrollTo(0, 0)
            R.id.health_posts -> returnToGuide()
            R.id.centers -> {
                val nav = findNavController()
                if (!nav.popBackStack(R.id.guide, false)) {
                    nav.navigate(R.id.guide, null, navOptions { popUpTo(R.id.home) })
                }
            }
            else -> openScreen(R.id.guide)
        }
    }
    quickActions.setOnClickListener { openScreen(R.id.quick_menu) }
}

// Return to guide
internal fun Fragment.returnToGuide() {
    val nav = findNavController()
    if (!isResumed || nav.currentDestination?.id != R.id.health_posts) return
    if (nav.previousBackStackEntry?.destination?.id == R.id.guide) {
        nav.popBackStack()
    } else {
        val options = navOptions {
            popUpTo(R.id.health_posts) { inclusive = true }
        }
        nav.navigate(R.id.guide, null, options)
    }
}

class HomeNavigationView(context: Context, attrs: AttributeSet) : ConstraintLayout(context, attrs) {
    private var backdrop: Backdrop? = null

    // Position navigation bar
    fun attachTo(content: ViewGroup) {
        forEach { it.outlineProvider = GlassOutline }
        val inset = content.paddingBottom
        doOnLayout { content.updatePadding(bottom = height - paddingTop + inset) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            backdrop = Backdrop(content)
            content.setOnScrollChangeListener { _, _, _, _, _ -> invalidate() }
            content.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
        }
    }

    // Replace missing shadow outline
    private object GlassOutline : ViewOutlineProvider() {
        // Round button shadows
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            outline.alpha = 0.5f
        }
    }

    // Update navigation layout
    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdrop?.updateMask()
    }

    // Draw navigation bar
    override fun dispatchDraw(canvas: Canvas) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canvas.isHardwareAccelerated) {
            backdrop?.draw(canvas)
        }
        super.dispatchDraw(canvas)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private inner class Backdrop(private val content: ViewGroup) {
        private val mask = Path()
        private val backgroundColor = context.getColor(R.color.rabi_bg)
        private val layer = RenderNode("Home navigation").apply {
            val radius = 12f * resources.displayMetrics.density
            setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        }

        // Update background shape
        fun updateMask() {
            layer.setPosition(0, 0, width, height)
            mask.rewind()
            forEach { child ->
                val radius = child.height / 2f
                mask.addRoundRect(
                    child.left.toFloat(), child.top.toFloat(), child.right.toFloat(), child.bottom.toFloat(),
                    radius, radius, Path.Direction.CW,
                )
            }
        }

        // Draw blurred background
        fun draw(canvas: Canvas) {
            val recording = layer.beginRecording()
            recording.drawColor(backgroundColor)
            recording.translate(
                (content.left - left).toFloat(),
                (content.top - top - content.scrollY).toFloat(),
            )
            val source = if (content is NestedScrollView) content.getChildAt(0) else content
            source.draw(recording)
            layer.endRecording()
            canvas.withSave {
                clipPath(mask)
                drawRenderNode(layer)
            }
        }
    }
}
