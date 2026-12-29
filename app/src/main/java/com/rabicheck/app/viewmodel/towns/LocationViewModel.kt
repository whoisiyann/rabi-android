package com.rabicheck.app.viewmodel.towns

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.Town
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal sealed interface LocationState {
    data object Idle : LocationState
    data object Finding : LocationState
    data object Denied : LocationState
    data object Unavailable : LocationState
    data class Located(val town: Town) : LocationState
}

internal class LocationViewModel(private val findTown: suspend () -> Town?) : ViewModel() {
    private val state = MutableStateFlow<LocationState>(LocationState.Idle)
    val uiState = state.asStateFlow()
    private val draft = MutableStateFlow<Town?>(null)
    val selectedTown = draft.asStateFlow()
    private var request: Job? = null

    // Select town manually
    fun chooseTown(town: Town?) {
        reset()
        draft.value = town
    }

    // Find current town
    fun locate() {
        if (request?.isActive == true) return
        state.value = LocationState.Finding
        request = viewModelScope.launch {
            val outcome = try {
                val town = withTimeoutOrNull(20_000) { findTown() }
                if (town == null) {
                    LocationState.Unavailable
                } else {
                    LocationState.Located(town)
                }
            } catch (_: IOException) {
                LocationState.Unavailable
            } catch (_: SecurityException) {
                LocationState.Denied
            } catch (_: IllegalArgumentException) {
                LocationState.Unavailable
            }
            ensureActive()
            if (outcome is LocationState.Located) {
                draft.value = outcome.town
            }
            state.value = outcome
        }
    }

    // Reset location search
    fun reset(denied: Boolean = false) {
        request?.cancel()
        request = null
        state.value = if (denied) LocationState.Denied else LocationState.Idle
    }
}
