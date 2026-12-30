package com.rabicheck.app.ui.centers

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.widget.FrameLayout
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.graphics.PathParser
import androidx.core.view.forEach
import com.rabicheck.app.R
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import com.rabicheck.app.viewmodel.centers.TripState
import java.text.NumberFormat
import kotlin.math.roundToInt

internal class CenterMapView(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    private val density = resources.displayMetrics.density
    private val target = (48 * density).roundToInt()
    private var clinics = emptyMap<String, Center>()
    private var selectedId: String? = null
    private var viewport: MapViewport? = null
    private var nearestId: String? = null
    private var trip = TripState()
    private val drawing = TripDrawing(density)
    private val base by lazy { RegionalMap(context) }
    var onChoose: (List<Center>) -> Unit = {}
    var limitHeight: ((preferred: Int, target: Int) -> Int)? = null

    init {
        // Keep west on left
        layoutDirection = LAYOUT_DIRECTION_LTR
        setWillNotDraw(false)
    }

    // Update clinic pins
    fun render(pins: List<Center>, selected: String?, nearest: String?, journey: TripState) {
        val next = pins.associateBy { it.id }
        if (next == clinics && selected == selectedId && trip == journey && nearest == nearestId) return
        nearestId = nearest
        trip = journey
        clinics = next
        selectedId = selected
        viewport = null
        requestLayout()
    }

    // Measure map size
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val mapWidth = MeasureSpec.getSize(widthMeasureSpec)
        // Leave room for controls
        val limit = if (clinics.isEmpty()) 300 else 420
        val preferred = minOf(mapWidth * 418 / 402, (limit * density).roundToInt())
        val heightLimit = limitHeight
        val mapHeight = if (heightLimit == null) preferred else heightLimit(preferred, target)
        val resized = mapWidth != measuredWidth || mapHeight != measuredHeight
        if (mapWidth >= target && (viewport == null || resized)) {
            val points = clinics.mapValues { entry -> checkNotNull(entry.value.point) }
            val map = MapViewport.province(mapWidth, mapHeight, target)
            viewport = map
            drawing.project(trip) { point ->
                android.graphics.PointF(map.x(point.longitude).toFloat(), map.y(point.latitude).toFloat())
            }
            removeAllViews()
            for (group in map.groups(points)) {
                addPin(this, group, clinics, selectedId)
            }
            base.prepare(map, mapWidth, mapHeight, this)
            invalidate()
        }
        val exactHeight = MeasureSpec.makeMeasureSpec(mapHeight, MeasureSpec.EXACTLY)
        super.onMeasure(widthMeasureSpec, exactHeight)
    }

    // Place clinic pin
    fun addPin(layer: FrameLayout, group: PinGroup, centers: Map<String, Center>, selectedId: String?) {
        val choices = group.ids.map { id -> centers.getValue(id) }
        val selected = selectedId in group.ids
        val pin = markerView(choices, selected, nearestId in group.ids)
        pin.setOnClickListener { onChoose(choices) }
        val position = LayoutParams(target, target, Gravity.TOP or Gravity.START)
        position.leftMargin = group.x - target / 2
        position.topMargin = group.y - target / 2
        layer.addView(pin, position)
    }

    // Create pin button
    private fun markerView(choices: List<Center>, selected: Boolean, nearest: Boolean): android.view.View {
        val ink = context.getColor(R.color.rabi_surface)
        val pin = if (choices.size == 1) {
            AppCompatImageButton(context).apply {
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
                setImageResource(R.drawable.ic_rabi_map_pin)
                imageTintList = ColorStateList.valueOf(ink)
                contentDescription = choices.single().name
            }
        } else {
            AppCompatTextView(context).apply {
                gravity = Gravity.CENTER
                setTextColor(ink)
                setTypeface(typeface, Typeface.BOLD)
                textSize = 15f
                val locale = resources.configuration.locales[0]
                val count = NumberFormat.getIntegerInstance(locale).format(choices.size)
                text = count
                contentDescription = resources.getString(R.string.map_group_size, count)
            }
        }
        pin.isSelected = selected
        pin.isFocusable = true
        val disc = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(context.getColor(if (selected) R.color.map_selected else R.color.map_pin))
            val border = if (nearest) R.color.rabi_blue else R.color.rabi_surface
            val width = if (nearest) 4 else 2
            setStroke((width * density).roundToInt(), context.getColor(border))
        }
        val marginDp = if (selected) 1 else 3
        pin.background = InsetDrawable(disc, (marginDp * density).roundToInt())
        if (choices.size == 1) {
            val inset = (12 * density).roundToInt()
            pin.setPadding(inset, inset, inset, inset)
        }
        pin.elevation = density * 2
        return pin
    }

    // Draw province overview
    fun drawOverview(canvas: Canvas) = base.draw(canvas)

    // Draw regional map
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawOverview(canvas)
        drawing.drawRoad(canvas)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        drawing.drawPosition(canvas)
    }
}

// Align roads and boundaries
private class RegionalMap(context: Context) {
    private val density = context.resources.displayMetrics.density
    private val water = context.getColor(R.color.map_water)
    private val land = context.getColor(R.color.map_land)
    private val street = context.getColor(R.color.map_street)
    private val highway = context.getColor(R.color.map_highway)
    private val ink = context.getColor(R.color.rabi_ink)
    private val gulfInk = context.getColor(R.color.map_gulf_label)
    private val nameSize = 12 * density * context.resources.configuration.fontScale.coerceAtMost(1.25f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        textSize = nameSize
    }
    private val outline = context.getColor(R.color.map_pin)
    private val sage = context.getColor(R.color.map_sage)
    private val source = context.resources.openRawResource(R.raw.pangasinan_map).bufferedReader().useLines { lines ->
        val province = Path().apply {
            for (ring in Pangasinan.rings) {
                for ((index, point) in ring.withIndex()) {
                    val x = ((point.longitude - 120) * 1000).toFloat()
                    val y = ((16 - point.latitude) * 1000).toFloat()
                    if (index == 0) moveTo(x, y) else lineTo(x, y)
                }
                close()
            }
        }
        // Use actual province outline
        listOf(province) + lines.drop(1).map { PathParser.createPathFromPathData(it) }
    }
    private val layers = List(source.size) { Path() }
    private val labels = mutableListOf<Pair<String, RectF>>()
    private lateinit var landFill: android.graphics.LinearGradient

    // Style map labels
    private fun labelStyle(name: String) {
        val gulf = name == "LINGAYEN GULF"
        paint.textSize = if (gulf) nameSize * 0.76f else nameSize
        paint.letterSpacing = if (gulf) 0.15f else 0f
    }

    // Prepare map layers
    fun prepare(map: MapViewport, width: Int, height: Int, markers: FrameLayout) {
        landFill = android.graphics.LinearGradient(
            0f, height * 0.2f, width.toFloat(), height * 0.8f,
            intArrayOf(sage, land, land, sage), floatArrayOf(0f, 0.31f, 0.62f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        val transform = android.graphics.Matrix().apply {
            setScale((map.x(121.0) - map.x(120.0)) / 1000f, (map.y(15.0) - map.y(16.0)) / 1000f)
            postTranslate(map.x(120.0).toFloat(), map.y(16.0).toFloat())
        }
        source.forEachIndexed { index, path -> path.transform(transform, layers[index]) }
        val occupied = mutableListOf<RectF>()
        markers.forEach { marker ->
            val params = marker.layoutParams as FrameLayout.LayoutParams
            val x = params.leftMargin.toFloat()
            val y = params.topMargin.toFloat()
            occupied += RectF(x, y, x + params.width, y + params.height)
        }
        labels.clear()
        // Place map label
        fun label(text: String, longitude: Double, latitude: Double) {
            labelStyle(text)
            val centerX = map.x(longitude)
            val centerY = map.y(latitude)
            val halfWidth = paint.measureText(text) / 2 + 4 * density
            for (shift in listOf(0, 11, -11)) {
                val labelY = centerY + shift * density
                val box = RectF(centerX - halfWidth, labelY - paint.textSize, centerX + halfWidth, labelY + paint.textSize)
                if (box.left < 0 || box.top < 0 || box.right > width || box.bottom > height) continue
                if (text != "LINGAYEN GULF" && shift != 0) {
                    val shiftedPoint = ClinicPoint(map.latitude(labelY), longitude)
                    if (!Pangasinan.contains(shiftedPoint)) continue
                }
                if (occupied.none { RectF.intersects(it, box) }) {
                    occupied += box
                    labels += text to box
                    return
                }
            }
        }
        label("LINGAYEN GULF", 120.23, 16.30)
        label("Dagupan", 120.34, 16.045)
        label("Bolinao", 119.893, 16.387)
        label("Alaminos", 119.98, 16.155)
        label("Urdaneta", 120.57, 15.98)
        label("San Carlos", 120.35, 15.93)
        label("Lingayen", 120.23, 16.02)
        label("Bayambang", 120.455, 15.81)
        label("Tayug", 120.745, 16.025)
        label("Dasol", 119.88, 15.96)
        label("Rosales", 120.63, 15.895)
    }

    // Draw roads and labels
    fun draw(canvas: Canvas) {
        canvas.drawColor(water)
        paint.style = Paint.Style.FILL
        paint.shader = landFill
        canvas.drawPath(layers[0], paint)
        paint.shader = null
        canvas.save()
        canvas.clipPath(layers[0])
        paint.style = Paint.Style.STROKE
        paint.color = street
        paint.strokeWidth = 2 * density
        canvas.drawPath(layers[1], paint)
        paint.strokeWidth = 4 * density
        canvas.drawPath(layers[2], paint)
        paint.color = highway
        paint.strokeWidth = 1.8f * density
        canvas.drawPath(layers[2], paint)
        canvas.restore()
        paint.color = land
        paint.strokeWidth = 2.6f * density
        canvas.drawPath(layers[0], paint)
        paint.color = outline
        paint.strokeWidth = 1.2f * density
        canvas.drawPath(layers[0], paint)
        for ((text, box) in labels) {
            labelStyle(text)
            val y = box.centerY() - (paint.ascent() + paint.descent()) / 2
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3 * density
            paint.color = if (text == "LINGAYEN GULF") water else land
            canvas.drawText(text, box.centerX(), y, paint)
            paint.style = Paint.Style.FILL
            paint.color = if (text == "LINGAYEN GULF") gulfInk else ink
            canvas.drawText(text, box.centerX(), y, paint)
        }
    }
}
