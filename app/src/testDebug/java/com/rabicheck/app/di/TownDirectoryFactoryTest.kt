package com.rabicheck.app.di

import androidx.lifecycle.viewmodel.CreationExtras
import com.rabicheck.app.MainDispatcherRule
import com.rabicheck.app.data.remote.TownDto
import com.rabicheck.app.data.repository.FakeTownRepository
import com.rabicheck.app.data.repository.RemoteTownRepository
import com.rabicheck.app.data.repository.TownRepository
import com.rabicheck.app.ui.towns.TownDirectoryUiState
import com.rabicheck.app.viewmodel.towns.TownDirectoryViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TownDirectoryFactoryTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private fun create(repository: TownRepository) =
        townDirectoryFactory(repository).create(TownDirectoryViewModel::class, CreationExtras.Empty)

    @Test
    fun fakeAndRemoteReturnEquivalentState() = runTest {
        val fake = create(FakeTownRepository())
        val remote = create(RemoteTownRepository {
            listOf(TownDto("test-north", "Demo North"), TownDto("test-south", "Demo South"))
        })

        runCurrent()
        assertTrue(fake.uiState.value is TownDirectoryUiState.Ready)
        assertEquals(fake.uiState.value, remote.uiState.value)
    }

    @Test
    fun debugScenariosDistinguishEmptyFromOffline() = runTest {
        val empty = create(FakeTownRepository(FakeTownRepository.Scenario.EMPTY))
        val offline = create(FakeTownRepository(FakeTownRepository.Scenario.OFFLINE))

        runCurrent()
        assertEquals(TownDirectoryUiState.Empty, empty.uiState.value)
        assertEquals(TownDirectoryUiState.Unavailable, offline.uiState.value)
    }
}
