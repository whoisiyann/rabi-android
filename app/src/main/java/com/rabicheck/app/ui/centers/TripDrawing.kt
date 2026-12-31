package com.rabicheck.app.ui.centers

import android.graphics.Canvas
import android.animation.ValueAnimator
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.animation.LinearInterpolator
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.viewmodel.centers.TripState

internal class TripDrawing(private val density: Float) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val blue = Color.rgb(23, 102, 224)
    private val path = Path()
    var dot: PointF? = null
        private set
    private var destination: ClinicPoint? = null
    private var displayed: ClinicPoint? = null
    private var motion: ValueAnimator? = null

    // Interpolate between fresh nearby fixes
    fun moveTo(point: ClinicPoint?, animate: Boolean = true, redraw: () -> Unit) {
        if (point == destination) return
        motion?.cancel()
        val start = displayed
        destination = point
        if (!animate || !ValueAnimator.areAnimatorsEnabled() || start == null || point == null ||
            com.rabicheck.app.data.model.distanceMeters(start, point) > 200) {
            displayed = point
            return
        }
        motion = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = FIX_MILLIS
            interpolator = LinearInterpolator()
            addUpdateListener {
                val t = it.animatedFraction
                displayed = ClinicPoint(start.latitude + (point.latitude - start.latitude) * t,
                    start.longitude + (point.longitude - start.longitude) * t)
                redraw()
            }
            start()
        }
    }

    fun stop() {
        motion?.cancel()
        motion = null
        displayed = destination
    }

    private val beam = RadialGradient(0f, 0f, 76f,
        intArrayOf(0xC43383FF.toInt(), 0x783383FF, 0x003383FF),
        floatArrayOf(0f, 0.42f, 1f), Shader.TileMode.CLAMP)

    fun projectDot(pixel: (ClinicPoint) -> PointF) {
        dot = displayed?.let(pixel)
    }

    // Follow the returned road points
    fun project(trip: TripState, pixel: (ClinicPoint) -> PointF) {
        projectDot(pixel)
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

    // Draw heading behind clinic pins
    fun drawHeading(canvas: Canvas, heading: Float?) {
        val point = dot ?: return
        if (heading == null) return
        canvas.save()
        canvas.translate(point.x, point.y)
        canvas.rotate(heading)
        canvas.scale(density, density)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.shader = beam
        canvas.drawArc(-76f, -76f, 76f, 76f, -125f, 70f, true, paint)
        paint.shader = null
        canvas.restore()
    }

    // Show the current location
    fun drawPosition(canvas: Canvas) {
        val point = dot ?: return
        paint.style = Paint.Style.FILL
        paint.color = 0x25206FFF
        canvas.drawCircle(point.x, point.y, 19 * density, paint)
        paint.color = 0x330B376C
        canvas.drawCircle(point.x, point.y + density, 11 * density, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(point.x, point.y, 10 * density, paint)
        paint.color = blue
        canvas.drawCircle(point.x, point.y, 7.5f * density, paint)
    }
}
