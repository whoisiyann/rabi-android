package com.rabicheck.app

import android.util.TypedValue
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rabicheck.app.databinding.ViewSplashBinding
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplashTest {
    @Test
    fun splashLayoutKeepsBrandAndThemeAfterRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            checkSplash(scenario)
            scenario.recreate()
            checkSplash(scenario)
        }
    }

    private fun checkSplash(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { activity ->
            val binding = ViewSplashBinding.inflate(activity.layoutInflater)
            val splash = binding.root
            val window = activity.resources.displayMetrics
            splash.measure(
                View.MeasureSpec.makeMeasureSpec(window.widthPixels, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(window.heightPixels, View.MeasureSpec.EXACTLY),
            )
            splash.layout(0, 0, window.widthPixels, window.heightPixels)
            val icon = binding.splashIcon
            val wordmark = binding.splashWordmark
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
