package com.rabicheck.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rabicheck.app.data.remote.SupabaseTownSource
import com.rabicheck.app.data.repository.RemoteTownRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SupabaseTownTest {
    @Test
    fun readsTownsWithPublishableKey() {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue(args.getString("liveSupabase") == "true")
        val repository = RemoteTownRepository(SupabaseTownSource::fetch)
        val towns = runBlocking { repository.getTowns() }
        val probe = towns.any { it.id == "rabi-smoke-20261226145459" && it.name == "Demo Town" }
        when (args.getString("probe")) {
            "present" -> assertTrue("Synthetic town unavailable", probe)
            "absent" -> assertTrue("Synthetic town visible", !probe)
        }
    }
}
