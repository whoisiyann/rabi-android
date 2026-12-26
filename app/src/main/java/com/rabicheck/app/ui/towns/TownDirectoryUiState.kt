package com.rabicheck.app.ui.towns

import com.rabicheck.app.data.model.Town

sealed interface TownDirectoryUiState {
    data object Loading : TownDirectoryUiState
    data object Unavailable : TownDirectoryUiState
    data object Empty : TownDirectoryUiState
    data class Ready(val query: String, val towns: List<Town>) : TownDirectoryUiState
}
