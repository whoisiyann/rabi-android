package com.rabicheck.app

import android.os.SystemClock
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.hamcrest.CoreMatchers.not
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingTest {
    @Test
    fun tourRestoresProgressAndReturnsFromHelpBeforeFinish() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitWelcome()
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
            assertLocationPreview()
            tap(R.id.up)
            visible(R.string.quick_title)
        }
    }

    @Test
    fun skipFromWelcomeOrTourStopsBeforePermissions() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.awaitWelcome()
            tap(R.id.first_aid)
            visible(R.string.aid_heading)
            pressBack()
            tap(R.id.skip_tour)
            assertLocationPreview()
            pressBack()
            tap(R.id.welcome_art)
            tap(R.id.skip)
            assertLocationPreview()
            pressBack()
            tap(R.id.back)
            visible(R.string.welcome_title)
        }
    }

    private fun ActivityScenario<MainActivity>.awaitWelcome() {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (SystemClock.uptimeMillis() < deadline) {
            var ready = false
            onActivity {
                ready = it.findViewById<View>(R.id.welcome)?.isShown == true &&
                    it.findViewById<View>(R.id.meet)?.isShown == false
            }
            if (ready) return
            SystemClock.sleep(50)
        }
        fail("Welcome did not appear automatically")
    }

    private fun assertLocationPreview() {
        visible(R.string.location_heading)
        for (button in listOf(R.id.allow_location, R.id.manual_location, R.id.home)) {
            onView(withId(button)).check(matches(not(isEnabled())))
        }
    }

    private fun tap(id: Int) {
        onView(withId(id)).perform(click())
    }

    private fun visible(text: Int) {
        onView(withText(text)).check(matches(isDisplayed()))
    }
}
