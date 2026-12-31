package com.rabicheck.app

import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.closeSoftKeyboard
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rabicheck.app.data.repository.OnboardingPreferences
import com.rabicheck.app.ui.home.QuickActionsDialog
import com.rabicheck.app.viewmodel.home.QuickActionsViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingTest {
    private val preferences = OnboardingPreferences(InstrumentationRegistry.getInstrumentation().targetContext)
    private var previousCompletion = false

    @Before
    fun startFresh() {
        previousCompletion = preferences.completed
        preferences.completed = false
    }

    @After
    fun restoreCompletion() {
        preferences.completed = previousCompletion
    }

    @Test
    fun languageSwitchKeepsWelcomeAttached() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.meet)
            scenario.continueToWelcome(R.id.meet)
            lateinit var title: TextView
            scenario.onActivity { title = it.findViewById(R.id.welcome_title) }
            val original = AppCompatDelegate.getApplicationLocales()
            try {
                for (language in listOf(R.id.filipino, R.id.english)) {
                    tap(language)
                    val deadline = SystemClock.uptimeMillis() + 5_000
                    while (true) {
                        var updated = false
                        scenario.onActivity {
                            assertSame(title, it.findViewById<View>(R.id.welcome_title))
                            val tag = it.resources.configuration.locales[0].language
                            updated = tag == (if (language == R.id.filipino) "fil" else "en") &&
                                title.text == it.getString(R.string.welcome_title)
                        }
                        if (updated) break
                        if (SystemClock.uptimeMillis() >= deadline) fail("Language switch timed out")
                        SystemClock.sleep(50)
                    }
                    visible(R.string.start_tour)
                    visible(R.string.aid_shortcut)
                }
            } finally {
                scenario.onActivity { AppCompatDelegate.setApplicationLocales(original) }
            }
        }
    }

    @Test
    fun meetWaitsForTapEvenAfterHelpAndRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.meet)
            SystemClock.sleep(1_200)
            visible(R.string.meet_hint)
            tap(R.id.first_aid)
            visible(R.string.aid_heading)
            pressBack()
            visible(R.string.meet_hint)
            scenario.recreate()
            visible(R.string.meet_hint)
            scenario.continueToWelcome(R.id.brand)
            visible(R.string.welcome_title)
        }
    }

    @Test
    fun tourRestoresProgressAndReturnsFromHelpBeforeFinish() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.meet)
            scenario.continueToWelcome(R.id.meet)
            tap(R.id.start_tour)
            visible(R.string.tour_check_title)
            tap(R.id.next)
            visible(R.string.tour_find_title)
            scenario.recreate()
            visible(R.string.tour_find_title)
            tap(R.id.first_aid)
            visible(R.string.aid_heading)
            tap(R.id.up)
            visible(R.string.tour_find_title)
            pressBack()
            visible(R.string.tour_check_title)
            tap(R.id.next)
            tap(R.id.next)
            visible(R.string.tour_share_title)
            tap(R.id.next)
            visible(R.string.tour_finish)
            tap(R.id.ask_wash)
            visible(R.string.aid_heading)
            pressBack()
            tap(R.id.ask_queue)
            visible(R.string.queue_answer)
            tap(R.id.dismiss_answer)
            tap(R.id.ask_queue)
            tap(R.id.close)
            visible(R.string.quick_title)
            tap(R.id.next)
            assertLocationOptions()
            tap(R.id.up)
            visible(R.string.quick_title)
        }
    }

    private fun captureLocation(name: String) {
        if (InstrumentationRegistry.getArguments().getString("captureCenters") != "true") return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        instrumentation.targetContext.cacheDir.resolve("centers-$name.png").outputStream().use {
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
        }
        bitmap.recycle()
    }

    @Test
    fun permissionIsOptionalAndManualSearchSurvivesRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.meet)
            scenario.continueToWelcome(R.id.meet)
            tap(R.id.skip_tour)
            captureLocation("province")
            tap(R.id.allow_location)
            visible(R.string.permission_title)
            captureLocation("permission")
            tap(R.id.deny)
            visible(R.string.location_denied)
            tap(R.id.manual_location)
            visible(R.string.town_title)
            tap(R.id.open_search)
            visible(R.string.town_find)
            scenario.recreate()
            visible(R.string.town_find)
            tap(R.id.clear)
            tap(R.id.close)
            tap(R.id.continue_setup)
            visible(R.string.getting_started_title)
        }
    }

    @Test
    fun skipFromWelcomeOrTourStopsBeforePermissions() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.meet)
            scenario.continueToWelcome(R.id.meet_hint)
            tap(R.id.first_aid)
            visible(R.string.aid_heading)
            pressBack()
            tap(R.id.skip_tour)
            assertLocationOptions()
            pressBack()
            tap(R.id.welcome_art)
            tap(R.id.skip)
            assertLocationOptions()
            pressBack()
            tap(R.id.back)
            visible(R.string.welcome_title)
        }
    }

    @Test
    fun gettingStartedReturnsFromHelpAndResetsReplay() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.meet)
            scenario.continueToWelcome(R.id.meet)
            tap(R.id.skip_tour)
            tap(R.id.continue_setup)
            visible(R.string.getting_started_title)
            tap(R.id.aid_shortcut)
            visible(R.string.aid_heading)
            pressBack()
            visible(R.string.getting_started_title)
            tap(R.id.change_language)
            visible(R.string.welcome_title)
            tap(R.id.skip_tour)
            tap(R.id.continue_setup)
            scenario.recreate()
            visible(R.string.getting_started_title)
            tap(R.id.replay_tour)
            scenario.awaitTransition(R.id.splash, R.id.meet)
            visible(R.string.meet_hint)
        }
    }

    @Test
    fun completedTourOpensHomeOnReturn() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.meet)
            scenario.continueToWelcome(R.id.meet)
            tap(R.id.skip_tour)
            tap(R.id.continue_setup)
            tap(R.id.go_home)
            visible(R.string.home_queue)
            tap(R.id.first_aid)
            visible(R.string.aid_heading)
            pressBack()
            visible(R.string.home_queue)
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.greeting)
            visible(R.string.home_queue)
        }
    }

    @Test
    fun guideRestoresSelectionAndReturnsToHomeFromEitherExit() {
        preferences.completed = true
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.guide_tab)
            onView(withId(R.id.home_tab)).check(matches(isSelected()))
            tap(R.id.guide_tab)
            visible(R.string.guide_title)
            tap(R.id.guide_tab)
            scenario.recreate()
            onView(withId(R.id.guide_tab)).check(matches(isSelected()))
            tap(R.id.quick_actions)
            visible(R.string.quick_timer)
            tap(R.id.close_menu)
            visible(R.string.guide_title)
            tap(R.id.observation)
            visible(R.string.guide_unavailable)
            tap(R.id.home_tab)
            visible(R.string.home_queue)
            tap(R.id.guide_tab)
            pressBack()
            onView(withId(R.id.home_tab)).check(matches(isSelected()))
        }
    }

    @Test
    fun woundTimerStartsDirectlyAndReturnsToTheFirstStep() {
        preferences.completed = true
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.guide_tab)
            tap(R.id.guide_tab)
            tap(R.id.wound)
            visible(R.string.wound_wash_title)
            tap(R.id.wash_timer)
            visible(R.string.wash_stop)
            onView(withId(R.id.countdown)).inRoot(isDialog()).check { view, _ ->
                val time = (view as TextView).text.toString()
                assertTrue("Expected MM:SS, got $time", time.matches(Regex("[0-9]{2}:[0-5][0-9]")))
                assertTrue("Unexpected starting time $time", time == "15:00" || time.startsWith("14:"))
                assertTrue(view.keepScreenOn)
                val spokenUnits = Regex("[0-9]+").findAll(view.contentDescription).map { it.value.toInt() }
                assertEquals(time.split(':').map { it.toInt() }, spokenUnits.toList())
            }
            scenario.recreate()
            onView(withId(R.id.countdown)).inRoot(isDialog()).check(matches(isDisplayed()))
            tap(R.id.help_action)
            visible(R.string.wound_wash_title)
            tap(R.id.up)
            visible(R.string.guide_title)
            pressBack()
            visible(R.string.home_queue)
        }
    }

    @Test
    fun elapsedTimerShowsCompletionAndReturnsToGuideWithoutReportingAWash() {
        preferences.completed = true
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.guide_tab)
            tap(R.id.guide_tab)
            tap(R.id.quick_actions)
            tap(R.id.wash)
            visible(R.string.wash_start)
            scenario.onActivity { activity ->
                val host = activity.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment
                val dialog = host.childFragmentManager.fragments.filterIsInstance<QuickActionsDialog>().single()
                // Use a start time exactly one interval ago, without changing the device clock.
                ViewModelProvider(dialog)[QuickActionsViewModel::class.java]
                    .startTimer(SystemClock.elapsedRealtime() - 900_000L)
            }
            visible(R.string.wash_finished)
            visible(R.string.wash_next)
            scenario.recreate()
            onView(withText(R.string.wash_finished)).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withId(R.id.countdown)).inRoot(isDialog()).check { view, _ ->
                assertEquals(View.GONE, view.visibility)
                assertFalse(view.keepScreenOn)
            }
            tap(R.id.help_action)
            visible(R.string.guide_title)
            tap(R.id.wound)
            repeat(3) { tap(R.id.next) }
            visible(R.string.wound_summary)
        }
    }

    @Test
    fun woundStepsAllowSkippingTimerRevisingDurationAndGoingBack() {
        preferences.completed = true
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.guide_tab)
            tap(R.id.guide_tab)
            tap(R.id.wound)
            visible(R.string.wound_wash_title)
            onView(withId(R.id.find_center)).check(matches(isEnabled()))
            tap(R.id.next)
            visible(R.string.wound_antiseptic_title)
            scenario.recreate()
            visible(R.string.wound_antiseptic_body)
            tap(R.id.next)
            visible(R.string.wound_dressing_title)
            visible(R.string.wound_finish)
            tap(R.id.next)
            visible(R.string.wound_question)
            visible(R.string.wound_summary)
            onView(withId(R.id.unsure)).check(matches(isCompletelyDisplayed()))
            onView(withId(R.id.finish_center)).check(matches(isEnabled()))
            for (choice in listOf(R.id.at_least, R.id.under, R.id.not_yet, R.id.unsure)) {
                tap(choice)
                onView(withId(choice)).check(matches(isSelected()))
            }
            scenario.recreate()
            visible(R.string.wound_preview_answer)
            onView(withId(R.id.unsure)).check(matches(isSelected()))
            pressBack()
            visible(R.string.wound_dressing_title)
            tap(R.id.up)
            visible(R.string.wound_antiseptic_title)
            pressBack()
            visible(R.string.wound_wash_title)
            pressBack()
            visible(R.string.guide_title)
        }
    }

    @Test
    fun quickActionsDismissAndRestoreTimerOnHome() {
        preferences.completed = true
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.quick_actions)
            tap(R.id.quick_actions)
            visible(R.string.quick_timer)
            tap(R.id.close_menu)
            tap(R.id.quick_actions)
            scenario.recreate()
            onView(withText(R.string.quick_emergency)).inRoot(isDialog()).check(matches(isDisplayed()))
            pressBack()
            tap(R.id.quick_actions)
            tap(R.id.emergency)
            visible(R.string.emergency_body)
            tap(R.id.help_action)
            tap(R.id.quick_actions)
            tap(R.id.wash)
            visible(R.string.wash_start)
            onView(withId(R.id.help_action)).inRoot(isDialog()).check(matches(isCompletelyDisplayed()))
            tap(R.id.help_action)
            visible(R.string.wash_stop)
            onView(withId(R.id.help_action)).inRoot(isDialog()).check(matches(isCompletelyDisplayed()))
            scenario.recreate()
            onView(withId(R.id.countdown)).inRoot(isDialog()).check(matches(isDisplayed()))
            tap(R.id.help_action)
            onView(withId(R.id.home_tab)).check(matches(isSelected()))
        }
    }

    @Test
    fun askRabiKeepsUnsentDraftAndReturnsToHome() {
        preferences.completed = true
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitTransition(R.id.splash, R.id.quick_actions)
            tap(R.id.quick_actions)
            tap(R.id.ask)
            visible(R.string.ask_heading)
            tap(R.id.about)
            visible(R.string.ask_help_title)
            tap(R.id.close)
            tap(R.id.examples)
            tap(R.id.more)
            visible(R.string.ask_initial)
            val sample = InstrumentationRegistry.getInstrumentation().targetContext.resources
                .getStringArray(R.array.ask_more_samples).first()
            onView(withText(sample)).perform(click())
            closeSoftKeyboard()
            onView(withId(R.id.question)).check(matches(withText(sample)))
            onView(withId(R.id.question)).perform(replaceText("Test draft"))
            tap(R.id.send)
            visible(R.string.ask_unavailable)
            scenario.recreate()
            onView(withId(R.id.question)).check(matches(withText("Test draft")))
            tap(R.id.first_aid)
            visible(R.string.aid_heading)
            pressBack()
            onView(withId(R.id.question)).check(matches(withText("Test draft")))
            tap(R.id.up)
            visible(R.string.home_queue)
        }
    }

    private fun ActivityScenario<MainActivity>.continueToWelcome(target: Int) {
        tap(target)
        awaitTransition(R.id.meet, R.id.welcome)
    }

    private fun ActivityScenario<MainActivity>.awaitTransition(from: Int, to: Int) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            var ready = false
            onActivity {
                ready = it.findViewById<View>(to)?.isShown == true &&
                    it.findViewById<View>(from)?.isShown != true
            }
            if (ready) return
            SystemClock.sleep(50)
        }
        fail("Introduction transition timed out")
    }

    private fun assertLocationOptions() {
        visible(R.string.location_heading)
        for (button in listOf(R.id.allow_location, R.id.manual_location)) {
            onView(withId(button)).check(matches(isEnabled()))
        }
    }

    private fun tap(id: Int) {
        onView(withId(id)).check { view, error ->
            if (error != null) throw error
            var parent = view.parent
            while (parent != null && parent !is androidx.core.widget.NestedScrollView) {
                parent = parent.parent
            }
            if (parent is androidx.core.widget.NestedScrollView) {
                val bounds = android.graphics.Rect()
                view.getDrawingRect(bounds)
                parent.offsetDescendantRectToMyCoords(view, bounds)
                parent.scrollTo(0, bounds.centerY() - parent.height / 2)
            }
        }.perform(click())
    }

    private fun visible(text: Int) {
        onView(withText(text)).check(matches(isDisplayed()))
    }
}
