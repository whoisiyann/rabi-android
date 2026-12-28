package com.rabicheck.app

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.repository.CenterRepository
import com.rabicheck.app.data.repository.OnboardingPreferences
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CenterListTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val now = Instant.parse("2026-12-28T02:00:00Z")
    private val town = Town("a", "North")
    private val clinic = Center("1", "Example Clinic", CenterType.ABTC, town, "Block A", now,
        mapOf(DayOfWeek.MONDAY to listOf(480 until 960)), null)
    private var clinics = listOf(clinic, clinic.copy(id = "2", name = "Example Rural Health Unit",
        type = CenterType.RHU, town = Town("b", "South"), hours = emptyMap()))
    private var offline = false

    @Test fun tabOpensAndReturnsHome() = withHome {
        val tab = allOf(withParent(withId(R.id.tabs)), hasDescendant(withText(R.string.home_centers)))
        onView(tab).perform(click())
        onView(tab).check(matches(isSelected()))
        capture("list")
        onView(withId(R.id.quick_actions)).perform(click())
        onView(withId(R.id.close_menu)).perform(click())
        onView(tab).check(matches(isSelected()))
        pressBack()
        onView(withId(R.id.home_tab)).check(matches(isSelected()))
    }

    @Test fun filtersSurviveRecreationAndClearLeavesHomeUntouched() = withHome(town) { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_town)).check(matches(withText("North")))
        onView(withId(R.id.center_rhu)).perform(click())
        onView(withId(R.id.state_title)).check(matches(withText(R.string.center_no_matches)))
        onView(withId(R.id.center_rhu)).perform(click())
        onView(withId(R.id.center_query)).perform(replaceText("CLIN"), closeSoftKeyboard())
        onView(withId(R.id.center_open)).perform(click())
        scenario.recreate()
        onView(withId(R.id.center_query)).check(matches(withText("CLIN")))
        onView(withId(R.id.center_open)).check(matches(isSelected()))
        onView(withText("Example Clinic")).check(matches(isDisplayed()))
        onView(withId(R.id.center_view)).perform(click())
        onView(withText("Block A")).check(matches(isDisplayed()))
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_rhu)).perform(click())
        onView(withId(R.id.center_clear)).perform(click())
        onView(withId(R.id.center_query)).check(matches(withText("")))
        onView(withId(R.id.center_town)).check(matches(withText(R.string.center_all)))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
        onView(withId(R.id.guide_tab)).perform(click())
        onView(withId(R.id.centers_tab)).perform(click())
        pressBack()
        onView(withId(R.id.guide_tab)).check(matches(isSelected()))
        pressBack()
        onView(withId(R.id.home_tab)).check(matches(isSelected()))
    }

    @Test fun retryFromOfflineReachesEmptyAndMapCanBeCancelled() {
        offline = true
        withHome { scenario ->
            onView(withId(R.id.guide_tab)).perform(click())
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withId(R.id.state_title)).check(matches(withText(R.string.center_unavailable)))
            capture("offline")
            scenario.onActivity {
                clinics = emptyList()
                offline = false
            }
            onView(withId(R.id.center_retry)).perform(click())
            onView(withId(R.id.state_title)).check(matches(withText(R.string.center_empty)))
            capture("empty")
            onView(withId(R.id.center_map)).perform(click())
            onView(withText(R.string.center_map_info)).check(matches(isDisplayed()))
            pressBack()
            onView(withId(R.id.center_info)).perform(click())
            onView(withText(R.string.center_info_body)).check(matches(isDisplayed()))
            pressBack()
            pressBack()
            onView(withId(R.id.guide_tab)).check(matches(isSelected()))
        }
    }

    @Test fun mapsWaitsForConfirmationEvenFromTheFooter() = withHome { scenario ->
        val links = mutableListOf<String>()
        val browser = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_VIEW) return null
                links.add(intent.dataString.orEmpty())
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        instrumentation.addMonitor(browser)
        try {
            onView(withId(R.id.centers_tab)).perform(click())
            scenario.onActivity {
                val list = it.findViewById<RecyclerView>(R.id.center_list)
                list.scrollToPosition(list.adapter!!.itemCount - 1)
            }
            onView(withId(R.id.center_maps)).perform(click())
            assertTrue(links.isEmpty())
            onView(withId(android.R.id.button1)).perform(click())
            assertEquals(listOf(
                "https://www.google.com/maps/search/?api=1&query=Animal+Bite+Treatment+Center+Pangasinan+Philippines",
            ), links)
        } finally {
            instrumentation.removeMonitor(browser)
        }
    }

    @Test fun clinicTypeAbbreviationsStayOnOneLine() = withHome { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        scenario.onActivity { activity ->
            for (id in listOf(R.id.center_abtc, R.id.center_rhu)) {
                val label = activity.findViewById<android.widget.TextView>(id)
                assertEquals(1, label.lineCount)
                assertEquals(0, label.layout.getEllipsisCount(0))
            }
        }
    }

    @Test fun staleWarningAndMapConfirmationAtTheEndOfTheList() = withHome { scenario ->
        clinics = (1..12).map { clinic.copy(id = it.toString()) }
        onView(withId(R.id.centers_tab)).perform(click())
        scenario.onActivity {
            val list = it.findViewById<RecyclerView>(R.id.center_list)
            list.scrollToPosition(list.adapter!!.itemCount - 1)
            offline = true
        }
        onView(withId(R.id.center_retry)).perform(click())
        onView(withId(R.id.state_body)).check(matches(allOf(isDisplayed(), withText(R.string.center_stale_body))))
        onView(withId(R.id.center_maps)).perform(click())
        onView(withText(R.string.center_map_info)).check(matches(isDisplayed()))
        pressBack()
        onView(withId(R.id.centers_tab)).check(matches(isSelected()))
    }

    @Test fun lastActionClearsNavigation() = withHome { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        capture("top")
        scenario.onActivity {
            val list = it.findViewById<RecyclerView>(R.id.center_list)
            list.scrollToPosition(list.adapter!!.itemCount - 1)
        }
        onView(withId(R.id.center_clear)).check(matches(isCompletelyDisplayed()))
        scenario.onActivity {
            val clear = it.findViewById<android.view.View>(R.id.center_clear)
            val nav = it.findViewById<android.view.View>(R.id.tabs)
            val point = IntArray(2)
            clear.getLocationOnScreen(point)
            val bottom = point[1] + clear.height
            nav.getLocationOnScreen(point)
            assertTrue(bottom <= point[1])
        }
        capture("bottom")
    }

    @Test fun publicDirectory() {
        assumeTrue(args.getString("liveSupabase") == "true")
        runBlocking {
            val results = CenterRepository().load()
            assertEquals(results.size, results.distinctBy { it.id }.size)
            instrumentation.sendStatus(0, android.os.Bundle().apply {
                putString("stream", "Verified directory rows: ${results.size}")
            })
        }
    }

    private fun withHome(saved: Town? = null, check: (ActivityScenario<MainActivity>) -> Unit) {
        val context = instrumentation.targetContext
        val preferences = OnboardingPreferences(context)
        val towns = TownPreferences(context)
        val completed = preferences.completed
        val previous = towns.selected
        preferences.completed = false
        towns.selected = saved
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val nav = (activity.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment).navController
                    val factory = viewModelFactory { initializer {
                        CenterListViewModel({ if (offline) throw IOException() else clinics }, { now })
                    } }
                    ViewModelProvider(nav.getViewModelStoreOwner(R.id.onboarding), factory)[CenterListViewModel::class.java]
                    nav.navigate(R.id.home, null, navOptions { popUpTo(R.id.intro) { inclusive = true } })
                }
                check(scenario)
            }
        } finally {
            preferences.completed = completed
            towns.selected = previous
        }
    }

    private fun capture(name: String) {
        if (args.getString("captureCenters") != "true") return
        SystemClock.sleep(400)
        val screenshot = instrumentation.uiAutomation.takeScreenshot()
        instrumentation.targetContext.cacheDir.resolve("centers-$name.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        screenshot.recycle()
    }
}
