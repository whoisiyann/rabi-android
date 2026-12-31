package com.rabicheck.app.ui.centers

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.graphics.withTranslation
import androidx.core.view.isVisible
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.databinding.ViewCenterMapBinding
import kotlin.math.roundToInt

internal data class LabelBox(val x: Int, val y: Int, val width: Int, val height: Int) {
    val right get() = x + width
    val bottom get() = y + height

    fun intersects(other: LabelBox, gap: Int): Boolean =
        right + gap > other.x && other.right + gap > x &&
            bottom + gap > other.y && other.bottom + gap > y
}

// Try both sides before stacking
internal fun placeLabel(
    marker: LabelBox,
    width: Int,
    height: Int,
    area: LabelBox,
    occupied: List<LabelBox>,
    gap: Int,
): LabelBox? {
    if (width > area.width || height > area.height) return null
    val middleX = (marker.x + (marker.width - width) / 2).coerceIn(area.x, area.right - width)
    val middleY = marker.y + (marker.height - height) / 2
    val left = LabelBox(marker.x - gap - width, middleY, width, height)
    val right = LabelBox(marker.right + gap, middleY, width, height)
    val sides = if (marker.x < area.x + area.width / 2) listOf(right, left) else listOf(left, right)
    val above = LabelBox(middleX, marker.y - gap - height, width, height)
    val below = LabelBox(middleX, marker.bottom + gap, width, height)
    return (sides + above + below).firstOrNull { box ->
        box.x >= area.x && box.right <= area.right && box.y >= area.y && box.bottom <= area.bottom &&
            occupied.none { it.intersects(box, gap) }
    }
}

// Outline names on busy streets
private class ClinicLabel @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, selected: Boolean = false,
) : AppCompatTextView(context, attrs) {
    private val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val outline = if (dark) 0xFC1C1C1E.toInt() else 0xFCFFFFFF.toInt()

    init {
        setTextColor(when {
            selected && dark -> 0xFFFFB9B6.toInt()
            selected -> 0xFFA51F20.toInt()
            dark -> 0xFFF4FFFC.toInt()
            else -> 0xFF123D40.toInt()
        })
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textSize = if (selected) 14f else 13f
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        gravity = Gravity.CENTER
        val edge = (4 * resources.displayMetrics.density).roundToInt()
        setPadding(edge, edge, edge, edge)
        includeFontPadding = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        val lines = layout ?: return
        canvas.withTranslation(totalPaddingLeft.toFloat(), totalPaddingTop.toFloat()) {
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = 3.8f * resources.displayMetrics.density
            paint.color = outline
            lines.draw(this)
            paint.style = Paint.Style.FILL
            paint.color = currentTextColor
        }
        super.onDraw(canvas)
    }
}

// Keep labels clear of controls
internal fun ViewCenterMapBinding.labelPins(
    overlay: FrameLayout,
    groups: List<PinGroup>,
    clinics: Map<String, Center>,
    selected: String?,
    dot: android.graphics.PointF?,
    target: Int,
    labels: MutableMap<String, TextView>,
) {
    val visible = mutableSetOf<String>()
    val gap = target / 12
    val top = mapTop.bottom - gap * 2
    val controls = myLocation.parent as View
    val bottom = controls.top + if (browseBottom.isVisible) browseBottom.top else osmCredit.top
    val area = LabelBox(gap, top + gap, streetMap.width - 2 * gap, bottom - top - 2 * gap)
    if (area.width < target || area.height < target) {
        labels.values.forEach { it.isVisible = false }
        return
    }
    val markers = groups.map { group ->
        LabelBox(group.x - target / 2, group.y - markerAnchor(group, selected, target), target, target)
    }
    val occupied = markers.toMutableList()
    occupied.add(LabelBox(controls.left + myLocation.left, controls.top + myLocation.top,
        myLocation.width, myLocation.height))
    if (dot != null) {
        occupied.add(LabelBox(dot.x.roundToInt() - target, dot.y.roundToInt() - target, target * 2, target * 2))
    }
    for ((index, group) in groups.withIndex()) {
        val id = selected?.takeIf { it in group.ids } ?: group.ids.singleOrNull() ?: continue
        val clinic = clinics[id] ?: continue
        val label = labels.getOrPut(id) {
            ClinicLabel(root.context, selected = selected == id).apply {
                text = clinic.name
                setOnClickListener { clinicMap.onChoose(listOf(clinic)) }
            }
        }
        val limit = minOf(area.width, target * 7 / 2)
        label.measure(View.MeasureSpec.makeMeasureSpec(limit, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val marker = markers[index]
        val box = placeLabel(marker, label.measuredWidth, label.measuredHeight, area, occupied, gap) ?: continue
        label.gravity = when {
            box.right <= marker.x -> Gravity.END
            box.x >= marker.right -> Gravity.START
            else -> Gravity.CENTER_HORIZONTAL
        }
        visible += id
        if (label.parent == null) {
            overlay.addView(label, FrameLayout.LayoutParams(box.width, box.height))
        } else if (label.layoutParams.width != box.width || label.layoutParams.height != box.height) {
            label.layoutParams = FrameLayout.LayoutParams(box.width, box.height)
        }
        label.translationX = box.x.toFloat()
        label.translationY = box.y.toFloat()
        occupied.add(box)
    }
    labels.forEach { (id, label) -> label.isVisible = id in visible }
}
