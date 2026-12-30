package com.rabicheck.app.ui.centers

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.viewmodel.centers.TripState

internal class TripDrawing(private val density: Float) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val blue = Color.rgb(23, 102, 224)
    private val path = Path()
    private var dot: PointF? = null

    // Follow the returned road points
    fun project(trip: TripState, pixel: (ClinicPoint) -> PointF) {
        dot = trip.position?.let(pixel)
        path.rewind()
        trip.road?.points?.forEachIndexed { index, point ->
            val position = pixel(point)
            if (index == 0) path.moveTo(position.x, position.y)
            else path.lineTo(position.x, position.y)
        }
    }

    // Keep the road easy to see
    fun drawRoad(canvas: Canvas) {
        if (path.isEmpty) return
        paint.style = Paint.Style.STROKE
        paint.color = Color.WHITE
        paint.strokeWidth = 7 * density
        canvas.drawPath(path, paint)
        paint.color = blue
        paint.strokeWidth = 4 * density
        canvas.drawPath(path, paint)
    }

    // Show the current location
    fun drawPosition(canvas: Canvas) {
        val point = dot ?: return
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(point.x, point.y, 9 * density, paint)
        paint.color = blue
        canvas.drawCircle(point.x, point.y, 6 * density, paint)
    }
}
