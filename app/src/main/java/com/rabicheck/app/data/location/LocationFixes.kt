package com.rabicheck.app.data.location

// Compare providers on the monotonic clock
internal class LocationFixes {
    private var lastTime = 0L
    private var lastAccuracy = Float.POSITIVE_INFINITY

    fun accept(time: Long, now: Long, accuracy: Float?, precise: Boolean): Boolean {
        if (time <= lastTime || now - time !in 0L..5_000_000_000L) return false
        if (precise && (accuracy == null || accuracy !in 0f..100f)) return false
        val radius = accuracy ?: Float.POSITIVE_INFINITY
        // Avoid bouncing between providers
        if (time - lastTime < 3_000_000_000L && radius > maxOf(25f, lastAccuracy * 3)) return false
        lastTime = time
        lastAccuracy = radius
        return true
    }
}
