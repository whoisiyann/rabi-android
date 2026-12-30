package com.rabicheck.app.ui.centers

import android.view.LayoutInflater
import android.widget.LinearLayout
import android.content.Context
import com.rabicheck.app.R
import com.rabicheck.app.databinding.ItemClinicHoursBinding
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

// Matching schedule groups
internal fun LinearLayout.showHours(hours: Map<DayOfWeek, List<IntRange>>) {
    removeAllViews()
    val weekdays = DayOfWeek.values().take(5)
    val weekend = DayOfWeek.values().drop(5)
    addDays(weekdays, R.string.detail_weekdays, hours)
    addDays(weekend, R.string.detail_weekend, hours)
}

private fun LinearLayout.addDays(
    days: List<DayOfWeek>,
    groupLabel: Int,
    hours: Map<DayOfWeek, List<IntRange>>,
) {
    val locale = resources.configuration.locales[0]
    fun DayOfWeek.label() = getDisplayName(TextStyle.FULL, locale)

    var start = days.first()
    for (day in days) {
        val slots = hours[day]
        if (day != days.last() && slots == hours[day.plus(1)]) continue
        val label = when {
            start == days.first() && day == days.last() -> context.getString(groupLabel)
            start == day -> day.label()
            else -> context.getString(R.string.detail_range, start.label(), day.label())
        }
        addHours(label, slots)
        start = day.plus(1)
    }
}

// Manila opening hours
private fun LinearLayout.addHours(label: String, intervals: List<IntRange>?) {
    val row = ItemClinicHoursBinding.inflate(LayoutInflater.from(context), this, false)
    row.days.text = label
    row.times.text = when {
        intervals == null -> context.getString(R.string.detail_hours_unknown)
        intervals.isEmpty() -> context.getString(R.string.detail_closed)
        intervals.singleOrNull() == (0 until 1440) -> context.getString(R.string.detail_all_day)
        else -> intervals.joinToString("\n") { slot ->
            context.getString(R.string.detail_range, context.time(slot.first), context.time(slot.last + 1))
        }
    }
    addView(row.root)
}

internal fun Context.time(minutes: Int): String {
    val pattern = if (minutes % 60 == 0) "h a" else "h:mm a"
    val format = DateTimeFormatter.ofPattern(pattern, resources.configuration.locales[0])
    return LocalTime.MIDNIGHT.plusMinutes(minutes.toLong()).format(format)
}
