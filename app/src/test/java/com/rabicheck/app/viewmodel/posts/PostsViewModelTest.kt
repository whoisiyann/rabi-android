package com.rabicheck.app.viewmodel.posts

import com.rabicheck.app.data.remote.ReleaseDto
import com.rabicheck.app.data.repository.PostsRepository
import com.rabicheck.app.data.repository.samplePost
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PostsViewModelTest {
    @Before fun setup() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun reset() = Dispatchers.resetMain()

    @Test
    fun slowRecheckCannotKeepAPairPastItsExpiry() = runTest {
        val start = Instant.parse("2026-12-28T00:00:00Z")
        val row = samplePost.copy(kind = "GUIDE", validThrough = start.plusSeconds(61).toString(),
            body = ReleaseDto.Body(items = listOf(ReleaseDto.Item("myth", "A"), ReleaseDto.Item("fact", "B"))))
        val model = PostsViewModel(PostsRepository(fetchGuides = { _, _, _ ->
            if (testScheduler.currentTime > 0) delay(10_000)
            listOf(row)
        }, now = { start.plusMillis(testScheduler.currentTime) }))
        val states = model.reader("fil", "MYTHS", row.id).toList()
        assertEquals(ReaderState.Missing, states.last())
        assertEquals(61_000L, testScheduler.currentTime)
    }

    @Test
    fun visibleReaderRechecksAndRemovesAWithdrawnGuideWithoutAnExpiry() = runTest {
        val start = Instant.parse("2026-12-28T00:00:00Z")
        val release = samplePost.copy(kind = "GUIDE",
            body = ReleaseDto.Body(items = listOf(ReleaseDto.Item("myth", "A"), ReleaseDto.Item("fact", "B"))))
        var reads = 0
        val model = PostsViewModel(PostsRepository(fetchGuides = { _, _, _ ->
            if (++reads <= 2) listOf(release) else emptyList()
        }, now = { start.plusMillis(testScheduler.currentTime) }))
        val states = model.reader("fil", "MYTHS", release.id).toList()
        assertEquals(ReaderState.Missing, states.last())
        assertEquals(1, states.filterIsInstance<ReaderState.Ready>().size)
        assertEquals(120_000L, testScheduler.currentTime)
    }

    @Test
    fun readerRetriesOfflineAndReplacesExpiredPairsWithMissing() = runTest {
        var offline = true
        val start = Instant.parse("2026-12-28T00:00:00Z")
        val row = samplePost.copy(kind = "GUIDE", validThrough = start.plusSeconds(1).toString(),
            body = ReleaseDto.Body(items = listOf(ReleaseDto.Item("myth", "A"), ReleaseDto.Item("fact", "B"))))
        val model = PostsViewModel(PostsRepository(fetchGuides = { _, _, _ ->
            if (offline) throw IOException()
            listOf(row)
        }, now = { start.plusMillis(testScheduler.currentTime) }))
        val reader = model.reader("fil", "MYTHS", null)
        assertEquals(listOf(ReaderState.Loading, ReaderState.Offline), reader.toList())
        offline = false
        val states = reader.toList()
        assertEquals(ReaderState.Loading, states.first())
        assertEquals("A", (states[1] as ReaderState.Ready).guide.items.first().instruction)
        assertEquals(ReaderState.Missing, states.last())
        assertEquals(1000L, testScheduler.currentTime)
        assertEquals(listOf(ReaderState.Loading, ReaderState.Missing), reader.toList())
    }

    @Test
    fun retryAndLocaleChangeClearPreviousResultsAndCancelSlowRequests() = runTest {
        var offline = true
        val model = PostsViewModel(PostsRepository(fetchPosts = { locale, _ ->
            if (offline) throw IOException()
            if (locale == "en") {
                delay(5000)
                emptyList()
            } else listOf(samplePost)
        }, now = { Instant.parse("2026-12-28T00:00:00Z") }))
        model.refresh("fil")
        runCurrent()
        assertTrue(model.state.value.failed)
        offline = false
        model.refresh("fil")
        runCurrent()
        assertFalse(model.state.value.failed)
        assertEquals("p", model.state.value.posts.single().id)
        model.refresh("en")
        runCurrent()
        assertTrue(model.state.value.loading)
        assertTrue(model.state.value.posts.isEmpty())
        model.refresh("fil")
        advanceUntilIdle()
        assertEquals("p", model.state.value.posts.single().id)
    }

    @Test
    fun nextPageFailureKeepsReadCardsAndRetryAvoidsDuplicates() = runTest {
        var attempt = 0
        val model = PostsViewModel(PostsRepository(
            fetchPosts = { _, offset ->
                if (offset == 0) List(50) { samplePost.copy(id = it.toString()) }
                else {
                    assertEquals(50, offset)
                    if (attempt++ == 0) throw IOException()
                    listOf(samplePost.copy(id = "49"), samplePost.copy(id = "50"))
                }
            },
            now = { Instant.parse("2026-12-28T00:00:00Z") },
        ))
        model.refresh("fil")
        runCurrent()
        model.more()
        runCurrent()
        assertTrue(model.state.value.failed)
        assertEquals(50, model.state.value.posts.size)
        model.more()
        runCurrent()
        assertFalse(model.state.value.failed)
        assertEquals(51, model.state.value.posts.size)
        assertEquals(null, model.state.value.next)
    }

    @Test
    fun expiredRowDoesNotHideLastPostAndReturningRestoresLoadedRange() = runTest {
        val start = Instant.parse("2026-12-28T00:00:00Z")
        val calls = mutableListOf<Int>()
        val model = PostsViewModel(PostsRepository(
            fetchPosts = { locale, offset ->
                calls.add(offset)
                val rows = List(51) { samplePost.copy(id = it.toString(), locale = locale) }
                if (testScheduler.currentTime < 1000) {
                    listOf(rows.first().copy(validThrough = start.plusSeconds(1).toString())) + rows.drop(1).take(49)
                } else rows.drop(1 + offset).take(50)
            },
            now = { start.plusMillis(testScheduler.currentTime) },
        ))
        model.refresh("fil")
        runCurrent()
        advanceTimeBy(1001)
        model.more()
        runCurrent()
        assertEquals(listOf(0, 49), calls)
        assertEquals("50", model.state.value.posts.last().id)
        model.refresh("fil", restore = true)
        runCurrent()
        assertEquals(listOf(0, 49, 0, 50), calls)
        assertEquals("50", model.state.value.posts.last().id)
        model.refresh("en", restore = true)
        runCurrent()
        assertEquals(0, calls.last())
    }

    @Test
    fun removesExpiredCardWhileFeedRemainsOpen() = runTest {
        val start = Instant.parse("2026-12-28T00:00:00Z")
        val model = PostsViewModel(PostsRepository(
            fetchPosts = { _, _ -> listOf(samplePost.copy(validThrough = start.plusSeconds(1).toString())) },
            now = { start.plusMillis(testScheduler.currentTime) },
        ))
        model.refresh("fil")
        runCurrent()
        assertEquals(1, model.state.value.posts.size)
        advanceTimeBy(1001)
        assertTrue(model.state.value.posts.isEmpty())
        assertFalse(model.state.value.failed)
    }
}
