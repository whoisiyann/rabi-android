package com.rabicheck.app.ui.centers

import android.content.Context
import android.util.AttributeSet
import android.widget.ScrollView
import androidx.core.view.isVisible
import com.rabicheck.app.viewmodel.centers.TripState

// Keep the map in view
internal class ClinicPanel(context: Context, attrs: AttributeSet) : ScrollView(context, attrs) {
    private var currentClinic: String? = null
    private var routing = false
    private var hasRoute = false
    private var following = false

    // Location fixes alone should never replay an entrance.
    fun show(visible: Boolean, clinic: String?, trip: TripState) {
        val route = trip.destination != null
        val ready = trip.road != null
        val entering = visible && (!isVisible || clinic != currentClinic || route != routing)
        val changing = visible && (hasRoute != ready || following != trip.following)
        hasRoute = ready
        following = trip.following
        currentClinic = clinic
        routing = route
        isVisible = visible
        if (entering || changing) {
            scrollTo(0, 0)
            if (entering) revealClinic(28) else revealClinic(10, fromAlpha = 0.78f)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(heightMeasureSpec)
        val limit = (available * 0.47f).toInt()
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(limit, MeasureSpec.AT_MOST))
    }
}
