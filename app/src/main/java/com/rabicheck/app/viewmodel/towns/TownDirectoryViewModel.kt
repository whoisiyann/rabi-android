package com.rabicheck.app.viewmodel.towns

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.repository.TownRepository
import com.rabicheck.app.ui.towns.TownDirectoryUiState
import com.rabicheck.app.utils.matchesDirectoryPrefix
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TownDirectoryViewModel(private val repository: TownRepository) : ViewModel() {
    private val _uiState = MutableStateFlow<TownDirectoryUiState>(TownDirectoryUiState.Loading)
    val uiState: StateFlow<TownDirectoryUiState> = _uiState.asStateFlow()

    private var directory = emptyList<Town>()
    private var query = ""

    init {
        load()
    }

    // Update town search
    fun onQueryChanged(value: String) {
        query = value
        if (directory.isNotEmpty()) showMatches()
    }

    // Retry loading towns
    fun retry() {
        when (uiState.value) {
            TownDirectoryUiState.Empty, TownDirectoryUiState.Unavailable -> load()
            else -> Unit
        }
    }

    // Load town list
    private fun load() {
        _uiState.value = TownDirectoryUiState.Loading
        viewModelScope.launch {
            try {
                val towns = repository.getTowns()
                directory = towns.toList()
                if (directory.isEmpty()) {
                    _uiState.value = TownDirectoryUiState.Empty
                } else {
                    showMatches()
                }
            } catch (_: IOException) {
                _uiState.value = TownDirectoryUiState.Unavailable
            }
        }
    }

    // Show matching towns
    private fun showMatches() {
        val prefix = query.trim()
        val matches = directory.filter { town ->
            town.name.matchesDirectoryPrefix(prefix)
        }
        _uiState.value = TownDirectoryUiState.Ready(query, matches)
    }
}
