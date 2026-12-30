package com.rabicheck.app.ui.centers

import android.content.Context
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
        val hours = listing.hoursText ?: getString(R.string.call_confirm)
        val schedule = listing.schedule ?: return hours
        return getString(R.string.bite_schedule, hours, schedule)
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
