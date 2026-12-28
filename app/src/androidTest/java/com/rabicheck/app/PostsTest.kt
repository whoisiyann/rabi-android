package com.rabicheck.app

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import android.widget.TextView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.isCompletelyDisplayed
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
            val linked = cards(language).first().copy(
                kind = "GUIDE", id = "guide0", guideId = null, title = "Guide A",
                body = ReleaseDto.Body(items = listOf(
                    ReleaseDto.Item("myth", "Claim A"), ReleaseDto.Item("fact", "Instruction A"),
                )),
            )
            listOf(linked.copy(id = "different", body = ReleaseDto.Body()), linked)
        },
    )) { scenario ->
        scenario.tapEntry(R.id.office_card)
        onView(withId(R.id.guide_tab)).check(matches(isSelected()))
        onView(withId(R.id.posts_list)).check(matches(isDisplayed()))
        capture("posts")
        onView(withText(R.string.posts_read_myths)).perform(click())
        onView(withText("Claim A")).check(matches(isDisplayed()))
        onView(withText("Instruction A")).check(matches(isDisplayed()))
        onView(withId(R.id.topic_heading)).check(matches(withText(R.string.guide_myths)))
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
    fun standaloneAdviceAndMythsRestoreTheRightTopic() = withHome(PostsRepository(
        fetchPosts = { _, _ -> emptyList() },
        fetchGuides = { language, topic, _ ->
            val items = when (topic) {
                "ADVICE" -> listOf(ReleaseDto.Item("do", "Detail A", "Heading A"), ReleaseDto.Item("avoid", "Detail B"))
                "MYTHS" -> listOf(ReleaseDto.Item("myth", "Claim B"), ReleaseDto.Item("fact", "Explanation B"))
                else -> error("Unexpected topic")
            }
            listOf(cards(language).first().copy(kind = "GUIDE", id = "article", topic = topic,
                guideId = null, body = ReleaseDto.Body(items = items)))
        },
    )) { scenario ->
        onView(withId(R.id.guide_tab)).perform(click())
        scenario.tapEntry(R.id.dos)
        onView(withText("Heading A")).check(matches(isDisplayed()))
        onView(withText("Detail A")).check(matches(isDisplayed()))
        onView(withText("Detail B")).check(matches(isDisplayed()))
        scenario.recreate()
        onView(withText("Detail A")).check(matches(isDisplayed()))
        onView(withId(R.id.topic_back)).perform(click())
        scenario.tapEntry(R.id.myths)
        onView(withText("Claim B")).check(matches(isDisplayed()))
        onView(withText("Explanation B")).check(matches(isDisplayed()))
        onView(withText("Heading A")).check(doesNotExist())
        pressBack()
        onView(withId(R.id.guide_heading)).check(matches(isDisplayed()))
    }

    @Test
    fun linkedGuideReturnsToTheLoadedPage() = checkPageReturn(offlineOnBack = false)

    @Test
    fun retryAfterGuideReturnsToTheLoadedPage() = checkPageReturn(offlineOnBack = true)

    private fun checkPageReturn(offlineOnBack: Boolean) {
        var offline = false
        val repo = PostsRepository(
            fetchPosts = { language, offset ->
                if (offline) throw IOException()
                val base = cards(language).first()
                if (offset == 0) List(50) { base.copy(id = "row$it", topic = "WOUND_CARE") }
                else listOf(base.copy(title = "Page two"))
            },
            fetchGuides = { language, _, _ ->
                listOf(cards(language).first().copy(id = "guide0", kind = "GUIDE", guideId = null,
                    body = ReleaseDto.Body(items = listOf(
                        ReleaseDto.Item("myth", "Claim"), ReleaseDto.Item("fact", "Correction"),
                    ))))
            },
        )
        withHome(repo) { scenario ->
            onView(withId(R.id.guide_tab)).perform(click())
            scenario.tapEntry(R.id.posts)
            scenario.onActivity { activity ->
                ViewModelProvider(activity)[PostsViewModel::class.java].more()
            }
            instrumentation.waitForIdleSync()
            scenario.onActivity { activity ->
                val list = activity.findViewById<RecyclerView>(R.id.posts_list)
                (list.layoutManager as LinearLayoutManager).scrollToPositionWithOffset(50, 0)
            }
            onView(withText("Page two")).check(matches(isDisplayed()))
            scenario.onActivity { activity ->
                val list = activity.findViewById<RecyclerView>(R.id.posts_list)
                val item = requireNotNull(list.findViewHolderForAdapterPosition(50)).itemView
                assertTrue(item.findViewById<View>(R.id.read_guide).performClick())
            }
            onView(withText("Correction")).check(matches(isDisplayed()))
            offline = offlineOnBack
            pressBack()
            if (offlineOnBack) {
                onView(withText(R.string.posts_error)).check(matches(isDisplayed()))
                offline = false
                onView(withText(R.string.town_retry)).perform(click())
            }
            onView(withText("Page two")).check(matches(isDisplayed()))
        }
    }

    @Test
    fun standaloneOfflineRetryEmptyPreviewAndHelp() {
        var offline = true
        withHome(PostsRepository(fetchPosts = { _, _ -> emptyList() }, fetchGuides = { _, _, _ ->
            if (offline) throw IOException()
            emptyList()
        })) { scenario ->
            onView(withId(R.id.guide_tab)).perform(click())
            scenario.tapEntry(R.id.dos)
            onView(withText(R.string.posts_guide_error)).check(matches(isDisplayed()))
            offline = false
            onView(withId(R.id.topic_retry)).perform(click())
            onView(withText(R.string.topic_empty)).check(matches(isDisplayed()))
            for ((id, name) in listOf(R.id.dos to "advice", R.id.myths to "myths")) {
                if (id == R.id.myths) scenario.tapEntry(id)
                scenario.tapEntry(R.id.topic_preview)
                onView(withId(R.id.preview_label)).check(matches(isDisplayed()))
                capture(name)
                scenario.recreate()
                onView(withId(R.id.preview_label)).check(matches(isDisplayed()))
                scenario.onActivity { activity ->
                    val scroll = activity.findViewById<androidx.core.widget.NestedScrollView>(R.id.topic_scroll)
                    scroll.scrollTo(0, scroll.getChildAt(0).height)
                }
                onView(withId(R.id.topic_centers)).check(matches(isCompletelyDisplayed()))
                onView(withId(R.id.topic_checker)).check(matches(isCompletelyDisplayed()))
                capture("$name-end")
                onView(withId(R.id.topic_checker)).perform(click())
                scenario.awaitChecker(open = true)
                onView(withText(R.string.checker_animal)).check(matches(isDisplayed()))
                scenario.onActivity {
                    assertTrue("Keep the topic behind the sheet", it.findViewById<View>(R.id.topic_checker)?.isShown == true)
                }
                onView(withId(R.id.checker_aid)).perform(androidx.test.espresso.action.ViewActions.scrollTo(), click())
                onView(withText(R.string.checker_aid_skin)).perform(click())
                scenario.onActivity { activity ->
                    val timer = activity.findViewById<View>(R.id.wash_timer)
                    timer.requestRectangleOnScreen(Rect(0, 0, timer.width, timer.height), true)
                }
                onView(withId(R.id.wash_timer)).check(matches(isDisplayed()))
                pressBack()
                onView(withText(R.string.checker_animal)).check(matches(isDisplayed()))
                pressBack()
                scenario.awaitChecker(open = false)
                onView(withId(R.id.topic_back)).perform(click())
                onView(withId(R.id.guide_heading)).check(matches(isDisplayed()))
            }
        }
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
