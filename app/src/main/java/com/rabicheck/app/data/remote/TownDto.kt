package com.rabicheck.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TownDto(
    val id: String,
    @SerialName("display_name") val displayName: String,
)
