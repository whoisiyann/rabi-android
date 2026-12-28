package com.rabicheck.app

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.action.ViewActions.swipeDown
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.rabicheck.app.data.repository.OnboardingPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

// Espresso can select the outgoing dialog while Material is still settling the sheet.
internal fun ActivityScenario<MainActivity>.awaitChecker(open: Boolean) {
    val deadline = SystemClock.uptimeMillis() + 5_000
    while (SystemClock.uptimeMillis() < deadline) {
        var ready = false
        onActivity { activity ->
            val host = activity.supportFragmentManager.primaryNavigationFragment
            val source = host?.childFragmentManager?.primaryNavigationFragment
            val sheet = source?.childFragmentManager?.fragments?.firstNotNullOfOrNull {
                it.view?.findViewById<View>(R.id.checker_sheet)
            }
            ready = if (open) {
                sheet != null && sheet.hasWindowFocus() &&
                    BottomSheetBehavior.from(sheet).state == BottomSheetBehavior.STATE_EXPANDED
            } else sheet == null && activity.hasWindowFocus()
        }
        if (ready) return
        SystemClock.sleep(32)
    }
    fail("Checker did not finish " + if (open) "opening" else "closing")
}

@RunWith(AndroidJUnit4::class)
class CheckerTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun tap(id: Int) = onView(withId(id)).perform(scrollTo(), click())
    private fun pick(text: Int) = onView(withText(text)).perform(scrollTo(), click())
    private fun visible(text: Int) = onView(withText(text)).perform(scrollTo()).check(matches(isDisplayed()))

    private fun ActivityScenario<MainActivity>.startCheck() {
        // A minimum scroll can leave the tap under Home's floating Guide tab on compact screens.
        onActivity { activity ->
            val scroll = activity.findViewById<NestedScrollView>(R.id.content)
            val button = activity.findViewById<View>(R.id.start_check)
            val bounds = Rect(0, 0, button.width, button.height)
            scroll.offsetDescendantRectToMyCoords(button, bounds)
            if (bounds.bottom > scroll.scrollY + scroll.height - scroll.paddingBottom) {
                scroll.scrollTo(0, bounds.centerY() - scroll.height / 2)
            }
        }
        onView(withId(R.id.start_check)).check(matches(isEnabled())).perform(click())
        awaitChecker(open = true)
    }

    @Test fun homeOpensAnimalSheet() = withHome { scenario ->
        scenario.startCheck()
        visible(R.string.checker_animal)
        scenario.onActivity {
            assertTrue("Home must stay visible behind the sheet", it.findViewById<View>(R.id.start_check)?.isShown == true)
        }
        onView(withId(R.id.checker_sheet)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withId(R.id.checker_outside)).check { view, _ ->
            assertTrue("Dim the source screen without covering it", view.background.alpha in 1..254)
            assertEquals(1f, view.alpha, 0.01f)
        }
        pressBack()
        scenario.awaitChecker(open = false)
        onView(withId(R.id.start_check)).check(matches(isDisplayed()))
        scenario.startCheck()
        tap(R.id.checker_close)
        scenario.awaitChecker(open = false)
        onView(withId(R.id.start_check)).check(matches(isDisplayed()))
        scenario.startCheck()
        onView(withId(R.id.checker_sheet)).perform(swipeDown())
        scenario.awaitChecker(open = false)
        onView(withId(R.id.start_check)).check(matches(isDisplayed()))
    }

    @Test fun branchesAndExitActions() = withHome { scenario ->
        scenario.startCheck()
        capture("d01")
        pick(R.string.checker_cat)
        visible(R.string.checker_contact)
        capture("d02")
        pick(R.string.checker_saliva)
        visible(R.string.checker_where)
        capture("d03")
        pick(R.string.checker_intact)
        visible(R.string.checker_intact_hint)
        capture("d06")
        tap(R.id.checker_back)
        pick(R.string.checker_mucosa)
        visible(R.string.checker_mucosa_title)
        onView(withId(R.id.result_wound)).check(matches(withEffectiveVisibility(Visibility.GONE)))
        capture("eyes")
        scenario.recreate()
        scenario.awaitChecker(open = true)
        visible(R.string.checker_mucosa_title)
        pressBack()
        visible(R.string.checker_where)
        pick(R.string.checker_wound)
        visible(R.string.checker_broken_hint)
        capture("d05")
        pressBack()
        pressBack()
        pick(R.string.checker_minor)
        visible(R.string.checker_surface_hint)
        capture("d04")
        pick(R.string.checker_head)
        visible(R.string.checker_assessment)
        capture("assessment")
        tap(R.id.result_back)
        pressBack()
        pick(R.string.checker_unsure)
        visible(R.string.checker_uncertain_hint)
        capture("d07")
        pick(R.string.checker_unsure)
        visible(R.string.checker_assessment)
        onView(withId(R.id.result_centers)).perform(scrollTo()).check(matches(isCompletelyDisplayed()))
        capture("assessment-end")
        tap(R.id.check_again)
        pick(R.string.checker_other)
        onView(withId(R.id.result_title)).check(matches(withText(R.string.checker_other_title)))
        capture("other")
        tap(R.id.result_home)
        onView(withId(R.id.start_check)).check(matches(isDisplayed()))
    }

    @Test fun helpDisplaysTheWholeRinseMessageAndBothActions() = withHome { scenario ->
        scenario.startCheck()
        tap(R.id.checker_aid)
        capture("help")
        onView(withText(R.string.checker_rinse)).check { view, _ ->
            val text = (view as TextView).layout
            val last = text.lineCount - 1
            assertEquals("Rinse instructions are shortened", 0, text.getEllipsisCount(last))
            assertEquals(view.text.length, text.getLineEnd(last))
        }
        onView(withText(R.string.topic_centers)).perform(scrollTo()).check(matches(isCompletelyDisplayed()))
        onView(withText(R.string.checker_aid_skin)).perform(scrollTo()).check(matches(isCompletelyDisplayed()))
        pressBack()
        visible(R.string.checker_animal)
    }

    @Test fun correctionAndPublicLinksPreserveTheDraft() = withHome { scenario ->
        val opened = mutableListOf<String>()
        val browser = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_VIEW) return null
                opened.add(intent.dataString.orEmpty())
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        instrumentation.addMonitor(browser)
        try {
            scenario.startCheck()
            pick(R.string.checker_dog)
            pick(R.string.checker_saliva)
            pick(R.string.checker_intact)
            onView(withText(R.string.checker_intact_hint)).check { view, _ ->
                val back = view.context.getString(R.string.tour_back)
                assertTrue("Use Back to correct the skin answer", (view as TextView).text.contains(back, true))
            }
            tap(R.id.checker_back)
            pick(R.string.checker_wound)
            visible(R.string.checker_broken_hint)
            pick(R.string.checker_hand)
            tap(R.id.result_centers)
            visible(R.string.checker_assessment)
            tap(R.id.result_source)
            visible(R.string.checker_assessment)
            assertEquals(listOf(
                "https://www.google.com/maps/search/?api=1&query=Animal+Bite+Treatment+Center+Pangasinan+Philippines",
                "https://www.who.int/news-room/fact-sheets/detail/rabies",
            ), opened)
            pressBack()
            visible(R.string.checker_broken_hint)
        } finally {
            instrumentation.removeMonitor(browser)
        }
    }

    @Test fun emergencyAndFirstAidPreserveTheCurrentQuestion() = withHome { scenario ->
        scenario.startCheck()
        pick(R.string.checker_dog)
        pick(R.string.checker_deep)
        scenario.recreate()
        visible(R.string.checker_broken_hint)
        onView(withId(R.id.checker_emergency)).perform(scrollTo()).check(matches(isCompletelyDisplayed()))
            .check { view, _ ->
                val point = IntArray(2)
                view.getLocationInWindow(point)
                val bars = ViewCompat.getRootWindowInsets(view)!!.getInsets(WindowInsetsCompat.Type.systemBars())
                assertTrue(point[1] + view.height <= view.rootView.height - bars.bottom)
            }
        capture("emergency-end")
        onView(withId(R.id.checker_emergency)).perform(click())
        onView(withText(R.string.emergency_body)).check(matches(isDisplayed()))
        pressBack()
        visible(R.string.checker_broken_hint)
        tap(R.id.checker_aid)
        scenario.onActivity { activity ->
            val maps = activity.findViewById<View>(R.id.maps)
            maps.requestRectangleOnScreen(Rect(0, 0, maps.width, maps.height), true)
        }
        onView(withId(R.id.maps)).check(matches(isDisplayed()))
        pressBack()
        visible(R.string.checker_broken_hint)
        pressBack()
        pick(R.string.checker_saliva)
        tap(R.id.checker_aid)
        onView(withText(R.string.checker_rinse)).check(matches(isDisplayed()))
        pressBack()
        visible(R.string.checker_where)
        tap(R.id.checker_close)
        scenario.awaitChecker(open = false)
        scenario.startCheck()
        visible(R.string.checker_animal)
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("captureChecker") != "true") return
        SystemClock.sleep(300)
        val screenshot = instrumentation.uiAutomation.takeScreenshot()
        instrumentation.targetContext.cacheDir.resolve("checker-$name.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        screenshot.recycle()
    }

    private fun withHome(test: (ActivityScenario<MainActivity>) -> Unit) {
        val preferences = OnboardingPreferences(instrumentation.targetContext)
        val wasComplete = preferences.completed
        preferences.completed = false
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity {
                    val host = it.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment
                    host.navController.navigate(R.id.home, null, navOptions { popUpTo(R.id.intro) { inclusive = true } })
                }
                instrumentation.waitForIdleSync()
                test(scenario)
            }
        } finally {
            preferences.completed = wasComplete
        }
    }
}
