package com.rabicheck.app.viewmodel.home

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeViewModelTest {
    @Test
    fun usesLocalDateAndTimeForGreeting() {
        val zone = ZoneId.of("Asia/Manila")
        val times = listOf(
            "2026-01-01T23:00:00Z" to Greeting.MORNING,
            "2026-01-02T04:00:00Z" to Greeting.AFTERNOON,
            "2026-01-02T10:00:00Z" to Greeting.EVENING,
        )
        for ((time, expected) in times) {
            val clock = Clock.fixed(Instant.parse(time), zone)
            val state = HomeViewModel(clock).uiState.value
            assertEquals(LocalDate.of(2026, 1, 2), state.date)
            assertEquals(expected, state.greeting)
        }
    }
}
