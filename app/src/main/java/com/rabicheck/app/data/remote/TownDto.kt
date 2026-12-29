package com.rabicheck.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// Details about one town
@Serializable
data class TownDto(
    val id: String,
    // Town name from the database
    @SerialName("display_name") val displayName: String,
)
