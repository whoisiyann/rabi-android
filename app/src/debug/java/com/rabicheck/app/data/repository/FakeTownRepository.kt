package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.Town
import java.io.IOException

class FakeTownRepository(
    private val scenario: Scenario = Scenario.READY,
) : TownRepository {
    enum class Scenario { READY, EMPTY, OFFLINE }

    // Simulate town results
    override suspend fun getTowns(): List<Town> = when (scenario) {
        Scenario.READY -> listOf(
            Town("test-north", "Demo North"),
            Town("test-south", "Demo South"),
        )
        Scenario.EMPTY -> emptyList()
        Scenario.OFFLINE -> throw IOException("Simulated offline directory")
    }
}
