package com.rabicheck.app.ui.centers

import android.content.Context
import android.util.AttributeSet
import android.widget.ScrollView

// Keep the map in view
internal class ClinicPanel(context: Context, attrs: AttributeSet) : ScrollView(context, attrs) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(heightMeasureSpec)
        val limit = (available * 0.47f).toInt()
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST))
    }
}
