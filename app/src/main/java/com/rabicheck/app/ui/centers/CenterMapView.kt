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
import java.text.NumberFormat
import kotlin.math.roundToInt

internal class CenterMapView(context: Context, attrs: AttributeSet) : FrameLayout(context, attrs) {
    private val density = resources.displayMetrics.density
    private val target = (48 * density).roundToInt()
    private var clinics = emptyMap<String, Center>()
    private var selectedId: String? = null
    private var viewport: MapViewport? = null
    private val base by lazy { RegionalMap(context) }
    var onChoose: (List<Center>) -> Unit = {}
    var limitHeight: ((preferred: Int, target: Int) -> Int)? = null

    init {
        // Geographic west stays on the left regardless of the reading direction.
        layoutDirection = LAYOUT_DIRECTION_LTR
        setWillNotDraw(false)
    }

    fun render(pins: List<Center>, selected: String?) {
        val next = pins.associateBy { it.id }
        if (next == clinics && selected == selectedId) return
        clinics = next
        selectedId = selected
        viewport = null
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        // Leave room for recovery controls above the floating dock when no pins are available.
        val limit = if (clinics.isEmpty()) 300 else 420
        val preferred = minOf(w * 418 / 402, (limit * density).roundToInt())
        val h = limitHeight?.invoke(preferred, target) ?: preferred
        if (w >= target && (viewport == null || w != measuredWidth || h != measuredHeight)) {
            val points = clinics.mapValues { checkNotNull(it.value.point) }
            val map = MapViewport.province(w, h, target)
            viewport = map
            removeAllViews()
            map.groups(points).forEach { addPin(this, it, clinics, selectedId) }
            base.prepare(map, w, h, this)
            invalidate()
        }
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY))
    }

    fun addPin(layer: FrameLayout, group: PinGroup, centers: Map<String, Center>, selectedId: String?) {
        val choices = group.ids.map(centers::getValue)
        val selected = selectedId in group.ids
        val pin = markerView(choices, selected)
        pin.setOnClickListener { onChoose(choices) }
        layer.addView(pin, LayoutParams(target, target, Gravity.TOP or Gravity.START).apply {
            leftMargin = group.x - target / 2
            topMargin = group.y - target / 2
        })
    }

    private fun markerView(choices: List<Center>, selected: Boolean): android.view.View {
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
                val count = NumberFormat.getIntegerInstance(resources.configuration.locales[0]).format(choices.size)
                text = count
                contentDescription = resources.getString(R.string.map_group_size, count)
            }
        }
        pin.isSelected = selected
        pin.isFocusable = true
        val disc = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(context.getColor(if (selected) R.color.map_selected else R.color.map_pin))
            setStroke((2 * density).roundToInt(), ink)
        }
        pin.background = InsetDrawable(disc, ((if (selected) 1 else 3) * density).roundToInt())
        if (choices.size == 1) {
            val inset = (12 * density).roundToInt()
            pin.setPadding(inset, inset, inset, inset)
        }
        pin.elevation = density * 2
        return pin
    }

    // The live map reuses this vector overview until the user zooms into street detail.
    fun drawOverview(canvas: Canvas) = base.draw(canvas)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawOverview(canvas)
    }
}

// Align the administrative outline with the bundled Natural Earth roads.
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
        // Replace the coarse Luzon land layer with the province and its islands.
        listOf(province) + lines.drop(1).map { PathParser.createPathFromPathData(it) }
    }
    private val layers = List(source.size) { Path() }
    private val labels = mutableListOf<Pair<String, RectF>>()
    private lateinit var landFill: android.graphics.LinearGradient

    private fun labelStyle(name: String) {
        val gulf = name == "LINGAYEN GULF"
        paint.textSize = if (gulf) nameSize * 0.76f else nameSize
        paint.letterSpacing = if (gulf) 0.15f else 0f
    }

    fun prepare(map: MapViewport, w: Int, h: Int, markers: FrameLayout) {
        landFill = android.graphics.LinearGradient(
            0f, h * 0.2f, w.toFloat(), h * 0.8f,
            intArrayOf(sage, land, land, sage), floatArrayOf(0f, 0.31f, 0.62f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        val transform = android.graphics.Matrix().apply {
            setScale((map.x(121.0) - map.x(120.0)) / 1000f, (map.y(15.0) - map.y(16.0)) / 1000f)
            postTranslate(map.x(120.0).toFloat(), map.y(16.0).toFloat())
        }
        source.forEachIndexed { i, path -> path.transform(transform, layers[i]) }
        val occupied = mutableListOf<RectF>()
        markers.forEach {
            val params = it.layoutParams as FrameLayout.LayoutParams
            val x = params.leftMargin.toFloat()
            val y = params.topMargin.toFloat()
            occupied += RectF(x, y, x + params.width, y + params.height)
        }
        labels.clear()
        fun label(text: String, lon: Double, lat: Double) {
            labelStyle(text)
            val x = map.x(lon)
            val y = map.y(lat)
            val half = paint.measureText(text) / 2 + 4 * density
            for (shift in listOf(0, 11, -11)) {
                val mid = y + shift * density
                val box = RectF(x - half, mid - paint.textSize, x + half, mid + paint.textSize)
                if (box.left < 0 || box.top < 0 || box.right > w || box.bottom > h) continue
                if (text != "LINGAYEN GULF" && shift != 0 &&
                    !Pangasinan.contains(ClinicPoint(map.latitude(mid), lon))) continue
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
