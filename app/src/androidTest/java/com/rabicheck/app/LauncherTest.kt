package com.rabicheck.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LauncherTest {
    @Test
    fun launcherResolvesToMainActivity() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)

        assertEquals("com.rabicheck.app", context.packageName)
        assertEquals(MainActivity::class.java.name, launch?.component?.className)
    }
}
