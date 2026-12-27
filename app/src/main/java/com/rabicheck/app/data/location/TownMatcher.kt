package com.rabicheck.app.data.location

import com.rabicheck.app.data.model.Town
import java.util.Locale

internal fun List<Town>.matchLocation(
    country: String?,
    province: String?,
    locality: String?,
): Town? {
    if (!country.equals("PH", ignoreCase = true)) return null
    if (province?.canonical() != "pangasinan") return null
    val name = locality?.canonical() ?: return null
    return singleOrNull { it.name.canonical() == name }
}

private fun String.canonical() = trim().lowercase(Locale.ROOT)
    .removePrefix("province of ")
    .removePrefix("municipality of ")
    .removePrefix("city of ")
    .removeSuffix(" city")
    .replace(Regex("^sta[.]? "), "santa ")
    .replace(Regex("^sto[.]? "), "santo ")
