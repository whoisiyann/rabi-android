package com.rabicheck.app.data.remote

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class TownDtoTest {
    @Test
    fun decodesPublicColumns() {
        val response = """[{"id":"001","display_name":"Demo North"}]"""
        val towns = Json.decodeFromString<List<TownDto>>(response)
        assertEquals(listOf(TownDto("001", "Demo North")), towns)
    }

    @Test(expected = SerializationException::class)
    fun rejectsMissingDisplayName() {
        Json.decodeFromString<List<TownDto>>("""[{"id":"001"}]""")
    }
}
