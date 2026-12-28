package com.rabicheck.app.data.repository

import com.rabicheck.app.data.remote.ReleaseDto
import com.rabicheck.app.data.remote.SupabasePostsSource
import java.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private val supabaseJson = Json { ignoreUnknownKeys = true }
internal val samplePost = supabaseJson.decodeFromString<ReleaseDto>(
    """{"id":"p","kind":"POST","topic":"MYTHS","guideId":"g","versionId":"v",
    "revision":1,"locale":"fil","title":"Pamagat","body":{"text":"Nilalaman"},
    "sources":[{"title":"Opisina","url":"https://example.org/review","section":"A"}],
    "reviewDate":"2026-12-20","publishedAt":"2026-12-21T00:00:00+00:00","validThrough":null}""",
)

class PostsRepositoryTest {
    private val now = Instant.parse("2026-12-28T01:00:00Z")
    private val post = samplePost
    private val guide = Json.decodeFromString<ReleaseDto>(
        """{"id":"g","kind":"GUIDE","topic":"MYTHS","locale":"fil","title":"Gabay",
        "body":{"items":[{"kind":"myth","instruction":"Una"},{"kind":"fact","instruction":"Pangalawa"}]},
        "sources":[{"title":"Office","url":"https://example.org","section":"B"}],
        "reviewDate":"2026-12-20","publishedAt":"2026-12-20T00:00:00Z"}""",
    )

    @Test
    fun mixedJsonPageRetainsValidRowsAndRawCursor() = runTest {
        val valid = supabaseJson.encodeToJsonElement(post)
        val releases = SupabasePostsSource.decode(JsonArray(List(49) { JsonObject(emptyMap()) } + valid))
        val repo = PostsRepository(fetchPosts = { _, _ -> releases }, now = { now })
        val page = repo.page("fil", 0)
        assertEquals("p", page.posts.single().id)
        assertEquals(50, page.next)
    }

    @Test
    fun filtersInvalidReleasesWithoutChangingServerOrderOrOffset() = runTest {
        val source = post.sources.single()
        val invalid = listOf(
            post.copy(locale = "en"), post.copy(validThrough = now.toString()),
            post.copy(validThrough = "bad"), post.copy(guideId = null), guide,
            post.copy(body = guide.body), post.copy(sources = emptyList()),
            post.copy(sources = listOf(source.copy(url = "javascript:alert(1)"))),
            post.copy(sources = listOf(source.copy(url = "https://user@example.org"))),
            post.copy(sources = listOf(source.copy(url = "https:///missing"))),
            post.copy(reviewDate = null), post.copy(publishedAt = null),
        )
        val repo = PostsRepository(fetchPosts = { language, offset ->
            assertEquals("fil", language)
            assertEquals(50, offset)
            invalid + listOf(post, post.copy(id = "a")) + List(48 - invalid.size) { guide }
        }, now = { now })
        val page = repo.page("fil", 50)
        assertEquals(100, page.next)
        assertEquals(listOf("p", "a"), page.posts.map { it.id })
        assertEquals("Nilalaman", page.posts.first().text)
        assertEquals("Opisina", page.posts.first().sources.single().title)
    }

    @Test
    fun standalonePicksFirstCurrentTopicInLanguageAcrossPagesAndKeepsOptionalTitles() = runTest {
        val advice = guide.copy(topic = "ADVICE", body = ReleaseDto.Body(items = listOf(
            ReleaseDto.Item("do", "One", "Heading"), ReleaseDto.Item("avoid", "Two"),
        )))
        val repo = PostsRepository(fetchGuides = { language, topic, offset ->
            assertEquals("fil", language)
            assertEquals("ADVICE", topic)
            if (offset == 0) List(50) { null } else listOf(guide, advice.copy(locale = "en"),
                advice.copy(validThrough = now.toString()), advice, advice.copy(id = "older", title = "Older"))
        }, now = { now })
        val result = requireNotNull(repo.guide("fil", "ADVICE", null))
        assertEquals("Gabay", result.title)
        assertEquals(listOf("Heading", null), result.items.map { it.title })
        assertEquals(listOf("One", "Two"), result.items.map { it.instruction })
        assertNull(repo.guide("fil", "ADVICE", "gone"))
    }

    @Test
    fun standaloneCanSkipBrokenPairsButPostCannotSwitchToAnotherRelease() = runTest {
        val bad = guide.copy(id = "broken", body = guide.body.copy(items = guide.body.items.take(1)))
        val repo = PostsRepository(fetchGuides = { _, _, _ -> listOf(bad, guide) }, now = { now })
        assertEquals(guide.title, repo.guide("fil", "MYTHS", null)?.title)
        assertNull(repo.guide("fil", "MYTHS", bad.id))
    }

    @Test
    fun rejectsUnpairedOrMisorderedClaimsAndUnrecognizedAdvice() = runTest {
        val (myth, fact) = guide.body.items
        val broken = listOf(listOf(myth), listOf(fact, myth), listOf(myth, fact, myth),
            listOf(myth, myth), listOf(fact, fact))
        for (items in broken) {
            val repo = PostsRepository(fetchGuides = { _, topic, _ ->
                listOf(guide.copy(topic = topic, body = ReleaseDto.Body(items = items)))
            }, now = { now })
            assertNull(repo.guide("fil", "MYTHS", "g"))
            assertNull(repo.guide("fil", "ADVICE", "g"))
        }
    }

    @Test
    fun resolvesOnlyExactCurrentGuideAndPreservesInstructionOrder() = runTest {
        val calls = mutableListOf<Int>()
        val repo = PostsRepository(fetchGuides = { language, topic, offset ->
            assertEquals("fil", language)
            assertEquals("MYTHS", topic)
            calls.add(offset)
            if (offset == 0) List(50) { guide.copy(id = "other") }
            else listOf(guide.copy(locale = "en"), guide.copy(topic = "ADVICE"),
                guide.copy(validThrough = now.toString()), guide)
        }, now = { now })
        val release = requireNotNull(repo.guide("fil", "MYTHS", "g"))
        assertEquals(listOf("Una", "Pangalawa"), release.items.map { it.instruction })
        assertEquals(listOf("myth", "fact"), release.items.map { it.kind })
        assertEquals(listOf(0, 50), calls)
        assertNull(repo.guide("fil", "MYTHS", "removed"))
    }
}
