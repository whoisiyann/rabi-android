package com.rabicheck.app.ui.centers

import android.content.Context
import android.util.AttributeSet
import android.widget.ScrollView
import androidx.core.view.isVisible

// Keep the map in view
internal class ClinicPanel(context: Context, attrs: AttributeSet) : ScrollView(context, attrs) {
    private var currentClinic: String? = null
    private var routing = false

    // Animate only a new preview
    fun show(visible: Boolean, clinic: String?, route: Boolean) {
        val entering = visible && (!isVisible || clinic != currentClinic || route != routing)
        currentClinic = clinic
        routing = route
        isVisible = visible
        if (entering) {
            scrollTo(0, 0)
            revealClinic()
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(heightMeasureSpec)
        val limit = (available * 0.47f).toInt()
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST))
    }
}
