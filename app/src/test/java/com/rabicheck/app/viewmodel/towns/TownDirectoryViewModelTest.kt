package com.rabicheck.app.viewmodel.towns

import com.rabicheck.app.MainDispatcherRule
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.ui.towns.TownDirectoryUiState
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TownDirectoryViewModelTest {
    private val north = Town("n", "Demo North")
    private val south = Town("s", "Demo South")

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun appliesQueryEnteredWhileLoading() = runTest {
        val model = TownDirectoryViewModel { listOf(north, south) }
        model.onQueryChanged(" demo N ")
        assertEquals(TownDirectoryUiState.Loading, model.uiState.value)

        runCurrent()
        assertEquals(TownDirectoryUiState.Ready(" demo N ", listOf(north)), model.uiState.value)
    }

    @Test
    fun clearingNoMatchRestoresDirectoryWithoutRefetching() = runTest {
        var reads = 0
        val model = TownDirectoryViewModel {
            reads++
            listOf(north, south)
        }
        runCurrent()

        model.onQueryChanged("absent")
        assertEquals(TownDirectoryUiState.Ready("absent", emptyList()), model.uiState.value)
        model.onQueryChanged("")
        assertEquals(TownDirectoryUiState.Ready("", listOf(north, south)), model.uiState.value)
        assertEquals(1, reads)
    }

    @Test
    fun emptyDirectoryCanBeReloaded() = runTest {
        var towns = emptyList<Town>()
        val model = TownDirectoryViewModel { towns }
        runCurrent()
        assertEquals(TownDirectoryUiState.Empty, model.uiState.value)

        towns = listOf(south)
        model.retry()
        runCurrent()
        assertEquals(TownDirectoryUiState.Ready("", towns), model.uiState.value)
    }

    @Test
    fun retryPreservesQueryAndIgnoresRepeatedTaps() = runTest {
        var reads = 0
        val model = TownDirectoryViewModel {
            reads++
            if (reads == 1) throw IOException()
            listOf(north, south)
        }
        model.onQueryChanged("Demo S")
        runCurrent()
        assertEquals(TownDirectoryUiState.Unavailable, model.uiState.value)

        model.retry()
        model.retry()
        assertEquals(TownDirectoryUiState.Loading, model.uiState.value)
        runCurrent()
        assertEquals(2, reads)
        assertEquals(TownDirectoryUiState.Ready("Demo S", listOf(south)), model.uiState.value)
    }
}
