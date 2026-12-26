package com.rabicheck.app

import android.util.TypedValue
import android.view.View
import android.widget.ImageView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplashTest {
    @Test
    fun splashKeepsBrandAndThemeAfterRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            checkSplash(scenario)
            scenario.recreate()
            checkSplash(scenario)
        }
    }

    private fun checkSplash(scenario: ActivityScenario<MainActivity>) {
        onView(withId(R.id.splash_icon)).check(matches(isDisplayed()))
        onView(withId(R.id.splash_wordmark)).check(matches(isDisplayed()))
        scenario.onActivity { activity ->
            val splash = activity.findViewById<View>(R.id.splash)
            val icon = activity.findViewById<ImageView>(R.id.splash_icon)
            val wordmark = activity.findViewById<ImageView>(R.id.splash_wordmark)
            val gap = activity.resources.getDimensionPixelSize(R.dimen.splash_icon_spacing)
            val background = TypedValue()

            assertNotNull(icon.drawable)
            assertNotNull(wordmark.drawable)
            assertEquals(activity.getString(R.string.app_name), wordmark.contentDescription)
            assertTrue(activity.theme.resolveAttribute(android.R.attr.windowBackground, background, true))
            assertEquals(activity.getColor(R.color.rabi_splash_background), background.data)
            assertEquals(
                activity.getColor(R.color.rabi_splash_wordmark),
                wordmark.imageTintList?.defaultColor,
            )
            assertEquals(gap, wordmark.top - icon.bottom)
            assertTrue(abs(icon.left + icon.right - splash.width) <= 1)
            assertTrue(abs(wordmark.left + wordmark.right - splash.width) <= 1)
            assertTrue(abs(icon.top - gap + wordmark.bottom - splash.height) <= 1)
        }
    }
}
