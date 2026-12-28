package com.rabicheck.app

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isSelected
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rabicheck.app.data.remote.ReleaseDto
import com.rabicheck.app.data.remote.SupabasePostsSource
import com.rabicheck.app.data.repository.OnboardingPreferences
import com.rabicheck.app.data.repository.PostsRepository
import com.rabicheck.app.viewmodel.posts.PostsViewModel
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PostsTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()

    @Test
    fun publicReads() {
        assumeTrue(args.getString("liveSupabase") == "true")
        runBlocking {
            for (language in listOf("en", "fil")) {
                val posts = SupabasePostsSource.posts(language, 0)
                assertTrue(posts.all { it != null && it.kind == "POST" && it.locale == language })
                val guides = SupabasePostsSource.guides(language, "WOUND_CARE", 0)
                assertTrue(guides.all { it != null && it.kind == "GUIDE" && it.locale == language })
            }
        }
    }

    @Test
    fun homeFeedAndMatchingGuide() = withHome(PostsRepository(
        fetchPosts = { language, _ -> cards(language) },
        fetchGuides = { language, topic, _ ->
            assertEquals("MYTHS", topic)
            listOf(cards(language).first().copy(
                kind = "GUIDE", id = "guide0", guideId = null, title = "Guide A",
                body = ReleaseDto.Body(items = listOf(ReleaseDto.Item("step", "Instruction A"))),
            ))
        },
    )) { scenario ->
        scenario.tapEntry(R.id.office_card)
        onView(withId(R.id.guide_tab)).check(matches(isSelected()))
        onView(withId(R.id.posts_list)).check(matches(isDisplayed()))
        capture("posts")
        onView(withText(R.string.posts_read_myths)).perform(click())
        onView(withText("Instruction A")).check(matches(isDisplayed()))
        pressBack()
        onView(withId(R.id.quick_actions)).perform(click())
        onView(withId(R.id.close_menu)).perform(click())
        onView(withId(R.id.posts_back)).perform(click())
        onView(withId(R.id.guide_heading)).check(matches(isDisplayed()))
        scenario.tapEntry(R.id.posts)
        onView(withId(R.id.guide_tab)).perform(click())
        onView(withId(R.id.guide_heading)).check(matches(isDisplayed()))
        pressBack()
        onView(withId(R.id.home_tab)).check(matches(isSelected()))
    }

    @Test
    fun offlineRetryEmptyAndFirstAid() {
        var offline = true
        withHome(PostsRepository(fetchPosts = { _, _ ->
            if (offline) throw IOException()
            emptyList()
        })) { scenario ->
            onView(withId(R.id.guide_tab)).perform(click())
            scenario.tapEntry(R.id.posts)
            onView(withText(R.string.posts_error)).check(matches(isDisplayed()))
            capture("offline")
            offline = false
            onView(withText(R.string.town_retry)).perform(click())
            onView(withText(R.string.guide_no_posts)).check(matches(isDisplayed()))
            capture("empty")
            onView(withId(R.id.posts_aid)).perform(click())
            onView(withId(R.id.wash_timer)).check(matches(isDisplayed()))
            pressBack()
            onView(withId(R.id.home_tab)).perform(click())
            onView(withId(R.id.home_tab)).check(matches(isSelected()))
        }
    }

    private fun withHome(repository: PostsRepository, check: (ActivityScenario<MainActivity>) -> Unit) {
        val preferences = OnboardingPreferences(instrumentation.targetContext)
        val previous = preferences.completed
        preferences.completed = false
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val factory = viewModelFactory { initializer { PostsViewModel(repository) } }
                    ViewModelProvider(activity, factory)[PostsViewModel::class.java]
                    val host = activity.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment
                    host.navController.navigate(R.id.home, null, navOptions { popUpTo(R.id.intro) { inclusive = true } })
                }
                check(scenario)
            }
        } finally {
            preferences.completed = previous
        }
    }

    private fun ActivityScenario<MainActivity>.tapEntry(id: Int) {
        instrumentation.waitForIdleSync()
        onActivity { activity ->
            if (id == R.id.office_card) {
                val expected = cards(activity.resources.configuration.locales[0].language).first().title
                assertEquals(expected, activity.findViewById<TextView>(R.id.post_title).text.toString())
            }
            assertTrue(activity.findViewById<View>(id).performClick())
        }
        instrumentation.waitForIdleSync()
    }

    private fun capture(name: String) {
        if (args.getString("captureFeed") != "true") return
        SystemClock.sleep(400)
        val screenshot = instrumentation.uiAutomation.takeScreenshot()
        instrumentation.targetContext.cacheDir.resolve("$name.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        screenshot.recycle()
    }

    private fun cards(language: String): List<ReleaseDto> {
        val fil = language == "fil"
        val titles = if (fil) listOf("Paano malalaman kung tama ang nabasa?", "Gabay mula sa Health Office",
            "Mga madalas itanong", "Tungkol sa pagmamasid")
        else listOf("How can I check what I read online?", "A guide from the Health Office",
            "Frequently asked questions", "About observation")
        return listOf("MYTHS", "WOUND_CARE", "ADVICE", "PET_TIPS").mapIndexed { i, topic ->
            ReleaseDto(
                id = "post$i", kind = "POST", topic = topic, guideId = "guide$i",
                locale = language, title = titles[i],
                body = ReleaseDto.Body(text = if (fil)
                    "Basahin ang gabay para sa karagdagang impormasyon. Makikita sa ibaba ang sanggunian ng Health Office para sa paksang ito."
                else "Read the full guide for more information on this topic. You can also check the reference shared by the Health Office below."),
                sources = listOf(ReleaseDto.Source("Example Office", "https://example.org", "A")),
                reviewDate = "2025-01-01", publishedAt = "2025-01-02T00:00:00Z",
            )
        }
    }
}
