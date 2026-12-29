package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.Town
import java.io.IOException

fun interface TownRepository {
    // Get all towns
    @Throws(IOException::class)
    suspend fun getTowns(): List<Town>
}
