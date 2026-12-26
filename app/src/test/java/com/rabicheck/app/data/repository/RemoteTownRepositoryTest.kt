package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.remote.TownDto
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteTownRepositoryTest {
    @Test
    fun mapsDisplayNamesAndPreservesIds() = runTest {
        val repository = RemoteTownRepository { listOf(TownDto("001", " Demo North ")) }

        assertEquals(listOf(Town("001", "Demo North")), repository.getTowns())
    }

    @Test(expected = IOException::class)
    fun rejectsDuplicateIds() = runTest {
        RemoteTownRepository {
            listOf(TownDto("1", "Demo North"), TownDto("1", "Demo South"))
        }.getTowns()
    }

    @Test(expected = IOException::class)
    fun rejectsBlankIds() = runTest {
        RemoteTownRepository { listOf(TownDto(" ", "Demo North")) }.getTowns()
    }

    @Test(expected = IOException::class)
    fun rejectsBlankNames() = runTest {
        RemoteTownRepository { listOf(TownDto("1", " ")) }.getTowns()
    }
}
