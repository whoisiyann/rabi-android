package com.rabicheck.app.ui.centers

import android.content.Context
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.rabicheck.app.data.model.CenterStatus
import com.rabicheck.app.data.model.VaccineNote
import com.rabicheck.app.data.model.VaccineStatus
import com.rabicheck.app.R
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.viewmodel.centers.CenterRow
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal fun Context.clinicType(center: Center): String = when (center.type) {
    CenterType.PRIVATE_ABC -> getString(R.string.private_abc)
    else -> center.type.name
}

// Separate public listings from confirmed clinics
internal fun Context.clinicSource(center: Center): String {
    val listing = center.listing
    val locale = resources.configuration.locales[0]
    if (listing != null) {
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
        return getString(R.string.center_listed, listing.sourceName, date.format(listing.checkedOn))
    }
    val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(Center.MANILA)
    return getString(R.string.center_verified, date.format(center.verifiedAt))
}

// Show actual hours when available
internal fun Context.scheduleLabel(center: Center): String {
    val listing = center.listing
    if (listing != null) {
        val hours = listing.hoursText?.let { displayHours(it) } ?: getString(R.string.call_confirm)
        val schedule = listing.schedule ?: return hours
        return getString(R.string.bite_schedule, hours, displayHours(schedule))
    }
    val today = java.time.LocalDate.now(Center.MANILA).dayOfWeek
    val slots = center.hours[today] ?: return getString(R.string.call_confirm)
    if (slots.isEmpty()) return getString(R.string.detail_closed)
    if (slots.singleOrNull() == (0 until 1440)) return getString(R.string.detail_all_day)
    return slots.joinToString(", ") { slot ->
        getString(R.string.detail_range, time(slot.first), time(slot.last + 1))
    }
}

// Describe distances without promising service
internal fun Context.distanceLabel(row: CenterRow, nearest: String?): String? {
    val meters = row.meters ?: return null
    val label = if (row.center.id == nearest) R.string.nearest_distance else R.string.direct_distance
    return getString(label, meters / 1000)
}


// Preserve schedule exceptions and cutoffs
internal fun Context.displayHours(raw: String): String {
    val locale = resources.configuration.locales[0]
    val days = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    return raw.replace(" / ", "\n")
        .replace("excl. holidays", getString(R.string.clinic_except_holidays))
        .replace("cutoff", getString(R.string.clinic_cutoff))
        .replace(Regex("\\b(Mo|Tu|We|Th|Fr|Sa|Su)\\b")) {
            java.time.DayOfWeek.of(days.indexOf(it.value) + 1)
                .getDisplayName(java.time.format.TextStyle.SHORT, locale)
        }
        .replace(Regex("\\b(?:[01]\\d|2[0-3]):[0-5]\\d\\b")) {
            java.time.LocalTime.parse(it.value).format(DateTimeFormatter.ofPattern("h:mm a", locale))
        }
}

internal fun android.widget.LinearLayout.stackButtons() {
    orientation = android.widget.LinearLayout.VERTICAL
    for (index in 0 until childCount) {
        val button = getChildAt(index)
        val params = button.layoutParams as android.widget.LinearLayout.LayoutParams
        params.width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
        params.weight = 0f
        params.topMargin = params.marginStart
        params.marginStart = 0
        button.layoutParams = params
    }
}

internal fun android.widget.TextView.smallIcon(icon: Int) {
    val size = (17 * resources.displayMetrics.density).toInt()
    val image = androidx.appcompat.content.res.AppCompatResources.getDrawable(context, icon)?.mutate()
    image?.setBounds(0, 0, size, size)
    image?.setTint(currentTextColor)
    setCompoundDrawablesRelative(image, null, null, null)
}

// Keep icons beside centered labels
internal fun MaterialButton.showAction(@StringRes label: Int, @DrawableRes symbol: Int) {
    val title = context.getString(label)
    if (text == title && icon != null) return
    text = title
    setIconResource(symbol)
}

internal fun MaterialButton.showPhone(available: Boolean) {
    if (available) showAction(R.string.pin_call, R.drawable.ic_clinic_call)
    else showAction(R.string.clinic_no_call, R.drawable.ic_rabi_info)
}

internal fun MaterialButton.showDirections(mapped: Boolean) {
    if (mapped) showAction(R.string.detail_directions, R.drawable.ic_clinic_directions)
    else showAction(R.string.clinic_no_pin, R.drawable.ic_rabi_info)
}

// Use only current verified reports
internal fun TextView.showStock(status: CenterStatus) {
    val (label, ink, fill) = when (status.report?.status) {
        VaccineStatus.AVAILABLE -> Triple(R.string.center_vaccine_available, R.color.rabi_green, R.color.rabi_mint)
        VaccineStatus.LIMITED -> Triple(R.string.center_vaccine_limited, R.color.rabi_ochre, R.color.rabi_butter)
        VaccineStatus.OUT_OF_STOCK -> Triple(R.string.center_vaccine_out, R.color.stock_out_ink, R.color.stock_out_fill)
        VaccineStatus.UNKNOWN -> Triple(R.string.center_vaccine_unknown, R.color.rabi_sub, null)
        null -> Triple(when {
            status.reportUnavailable -> R.string.stock_unavailable
            status.lastReportAt != null -> R.string.stock_expired
            else -> R.string.stock_awaiting
        }, R.color.rabi_sub, null)
    }
    if (text == context.getString(label)) return
    setText(label)
    setTextColor(context.getColor(ink))
    backgroundTintList = null
    setBackgroundResource(if (fill == null) R.drawable.bg_stock_unknown else R.drawable.bg_map_pill)
    if (fill != null) backgroundTintList = context.getColorStateList(fill)
    smallIcon(R.drawable.ic_rabi_shield)
}

// Format staff updates in Manila time
internal fun TextView.showReport(status: CenterStatus, includeNote: Boolean = false) {
    val timestamp = status.lastReportAt
    isVisible = timestamp != null
    if (timestamp == null) {
        text = null
        return
    }
    val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(resources.configuration.locales[0]).withZone(Center.MANILA)
    val label = if (status.report == null) R.string.stock_last else R.string.center_report
    val updated = context.getString(label, date.format(timestamp))
    val note = when (status.report?.note) {
        VaccineNote.SUPPLY_CONFIRMED -> R.string.stock_note_confirmed
        VaccineNote.CALL_FIRST -> R.string.stock_note_call
        VaccineNote.CHECK_ALTERNATIVES -> R.string.stock_note_alternatives
        VaccineNote.NO_CURRENT_REPORT -> R.string.stock_note_unknown
        null -> null
    }
    val message = if (includeNote && note != null) updated + "\n" + context.getString(note) else updated
    if (text != message) text = message
}
