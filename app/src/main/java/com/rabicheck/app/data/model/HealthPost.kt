package com.rabicheck.app.data.model

import java.time.Instant

internal data class HealthSource(val title: String, val url: String, val section: String)

internal data class HealthPost(
    val id: String,
    val guideId: String,
    val topic: String,
    val title: String,
    val text: String,
    val sources: List<HealthSource>,
    val expires: Instant?,
)

internal data class GuideItem(val kind: String, val instruction: String, val title: String? = null)

internal data class HealthGuide(
    val title: String,
    val items: List<GuideItem>,
    val sources: List<HealthSource>,
    val expires: Instant?,
)
