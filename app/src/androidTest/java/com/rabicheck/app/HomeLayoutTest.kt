package com.rabicheck.app

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View.MeasureSpec
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rabicheck.app.databinding.FragmentHomeBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class HomeLayoutTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_Rabi)

    @Test
    fun townFitsItsNameWithoutMovingToolbarActions() = instrumentation.runOnMainSync {
        val home = FragmentHomeBinding.inflate(LayoutInflater.from(context))
        with(home.header) {
            for (width in listOf(320, 402)) {
                townName.text = "Agno"
                home.layoutAt(width)
                val shortWidth = town.width
                val bell = notifications.left

                townName.text = "San Carlos City"
                home.layoutAt(width)
                assertTrue(town.width > shortWidth)
                assertEquals(bell, notifications.left)
                assertTrue(town.right < notifications.left)
                assertTrue(town.getChildAt(town.childCount - 1).right <= town.width)
                assertEquals(0, townName.layout.getEllipsisCount(townName.lineCount - 1))
            }
        }
    }

    @Test
    fun floatingControlsUseOneBottomInsetAndStayAboveSystemButtons() = instrumentation.runOnMainSync {
        val home = FragmentHomeBinding.inflate(LayoutInflater.from(context))
        val density = context.resources.displayMetrics.density
        home.root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
        for (barDp in listOf(0, 16, 24, 48)) {
            val bars = Insets.of(0, 0, 0, (barDp * density).roundToInt())
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), bars)
                .setInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars(), bars)
                .build()
            ViewCompat.dispatchApplyWindowInsets(home.root, insets)
            home.layoutAt(392)
            with(home.bottomNavigation) {
                val gap = home.root.height - (root.top + tabs.bottom)
                assertEquals((maxOf(16, barDp) * density).roundToInt(), gap)
                assertEquals((56 * density).roundToInt(), tabs.height)
                assertEquals(tabs.top, quickActions.top)
                assertEquals(tabs.bottom, quickActions.bottom)
            }
        }
    }

    @Test
    fun lastCardScrollsAboveTheFloatingControls() = instrumentation.runOnMainSync {
        val home = FragmentHomeBinding.inflate(LayoutInflater.from(context))
        with(home) {
            bottomNavigation.root.attachTo(content)
            layoutAt(320)
            content.scrollTo(0, content.getChildAt(0).height)
            val tabs = bottomNavigation.tabs
            val plus = bottomNavigation.quickActions
            assertTrue(tabs.right < plus.left)
            assertEquals(plus.width, plus.height)
            assertTrue(tabs.left > 0 && plus.right < root.width)
            assertTrue(cards.root.bottom - content.scrollY <= bottomNavigation.root.top + tabs.top)
        }
    }

    private fun FragmentHomeBinding.layoutAt(widthDp: Int) {
        val density = context.resources.displayMetrics.density
        val width = (widthDp * density).roundToInt()
        val height = (568 * density).roundToInt()
        root.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, width, height)
    }
}
