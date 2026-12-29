package com.rabicheck.app.data.location

import com.rabicheck.app.data.model.Town
import java.util.Locale

// Find one matching town
internal fun List<Town>.matchLocation(
    country: String?,
    province: String?,
    locality: String?,
): Town? {
    if (!country.equals("PH", ignoreCase = true)) return null
    if (province == null || province.normalizedName() != "pangasinan") return null
    if (locality == null) return null

    val townName = locality.normalizedName()
    return singleOrNull { town ->
        town.name.normalizedName() == townName
    }
}

// Standardize place names
private fun String.normalizedName(): String {
    val lowercaseName = trim().lowercase(Locale.ROOT)
    val nameWithoutLabels = lowercaseName
        .removePrefix("province of ")
        .removePrefix("municipality of ")
        .removePrefix("city of ")
        .removeSuffix(" city")

    return nameWithoutLabels
        .replace(Regex("^sta[.]? "), "santa ")
        .replace(Regex("^sto[.]? "), "santo ")
}
