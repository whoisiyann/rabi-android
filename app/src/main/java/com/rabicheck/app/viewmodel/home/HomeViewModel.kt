package com.rabicheck.app.viewmodel.home

import androidx.lifecycle.ViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class Greeting { MORNING, AFTERNOON, EVENING }

data class HomeUiState(val date: LocalDate, val greeting: Greeting)

class HomeViewModel(private val clock: Clock = Clock.systemDefaultZone()) : ViewModel() {
    private val state = MutableStateFlow(currentGreeting())
    val uiState = state.asStateFlow()

    // Refresh home greeting
    fun refresh() {
        state.value = currentGreeting()
    }

    // Choose greeting by time
    private fun currentGreeting(): HomeUiState {
        val now = LocalDateTime.now(clock)
        val greeting = when (now.hour) {
            in 5..11 -> Greeting.MORNING
            in 12..17 -> Greeting.AFTERNOON
            else -> Greeting.EVENING
        }
        return HomeUiState(now.toLocalDate(), greeting)
    }
}
