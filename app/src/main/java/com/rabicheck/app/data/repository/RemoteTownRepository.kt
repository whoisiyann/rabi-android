package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.remote.TownDto
import java.io.IOException

class RemoteTownRepository(
    private val fetch: suspend () -> List<TownDto>,
) : TownRepository {
    override suspend fun getTowns(): List<Town> {
        val ids = mutableSetOf<String>()
        return fetch().map { dto ->
            if (dto.id.isBlank() || dto.displayName.isBlank() || !ids.add(dto.id)) {
                throw IOException("Invalid town directory")
            }
            Town(dto.id, dto.displayName.trim())
        }
    }
}
