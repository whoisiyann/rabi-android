package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.remote.TownDto
import java.io.IOException

class RemoteTownRepository(
    private val fetch: suspend () -> List<TownDto>,
) : TownRepository {
    // Check town list
    override suspend fun getTowns(): List<Town> {
        val seenIds = mutableSetOf<String>()
        val towns = mutableListOf<Town>()
        val rows = fetch()
        for (row in rows) {
            if (row.id.isBlank() || row.displayName.isBlank() || row.id in seenIds) {
                throw IOException("Invalid town directory")
            }
            seenIds.add(row.id)
            val name = row.displayName.trim()
            towns.add(Town(row.id, name))
        }
        return towns
    }
}
