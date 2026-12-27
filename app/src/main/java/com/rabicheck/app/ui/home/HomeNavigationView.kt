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
import com.rabicheck.app.R
import com.rabicheck.app.databinding.ViewHomeNavigationBinding
import com.rabicheck.app.ui.onboarding.openScreen

internal fun Fragment.bindHomeNavigation(
    navigation: ViewHomeNavigationBinding,
    content: NestedScrollView,
    @IdRes destination: Int,
) = with(navigation) {
    root.attachTo(content)
    homeTab.isSelected = destination == R.id.home
    guideTab.isSelected = destination == R.id.guide
    homeTab.setOnClickListener {
        if (it.isSelected) content.smoothScrollTo(0, 0)
        else findNavController().popBackStack(R.id.home, false)
    }
    guideTab.setOnClickListener {
        if (it.isSelected) content.smoothScrollTo(0, 0)
        else openScreen(R.id.guide)
    }
    quickActions.setOnClickListener { openScreen(R.id.quick_menu) }
}

class HomeNavigationView(context: Context, attrs: AttributeSet) : ConstraintLayout(context, attrs) {
    private var backdrop: Backdrop? = null

    fun attachTo(content: NestedScrollView) {
        forEach { it.outlineProvider = GlassOutline }
        doOnLayout { content.updatePadding(bottom = height - paddingTop) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            backdrop = Backdrop(content)
            content.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, _, _, _ ->
                invalidate()
            })
        }
    }

    // The gradient background has no usable shadow outline.
    private object GlassOutline : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
            outline.alpha = 0.5f
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) backdrop?.updateMask()
    }

    override fun dispatchDraw(canvas: Canvas) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && canvas.isHardwareAccelerated) {
            backdrop?.draw(canvas)
        }
        super.dispatchDraw(canvas)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private inner class Backdrop(private val content: NestedScrollView) {
        private val mask = Path()
        private val backgroundColor = context.getColor(R.color.rabi_bg)
        private val layer = RenderNode("Home navigation").apply {
            val radius = 12f * resources.displayMetrics.density
            setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        }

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

        fun draw(canvas: Canvas) {
            val recording = layer.beginRecording()
            recording.drawColor(backgroundColor)
            recording.translate(
                (content.left - left).toFloat(),
                (content.top - top - content.scrollY).toFloat(),
            )
            content.getChildAt(0).draw(recording)
            layer.endRecording()
            canvas.withSave {
                clipPath(mask)
                drawRenderNode(layer)
            }
        }
    }
}
