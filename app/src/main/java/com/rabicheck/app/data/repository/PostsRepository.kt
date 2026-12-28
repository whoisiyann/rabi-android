package com.rabicheck.app.data.repository

import com.rabicheck.app.data.model.GuideItem
import com.rabicheck.app.data.model.HealthGuide
import com.rabicheck.app.data.model.HealthPost
import com.rabicheck.app.data.model.HealthSource
import com.rabicheck.app.data.remote.ReleaseDto
import com.rabicheck.app.data.remote.SupabasePostsSource
import java.net.URI
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate

private const val PAGE_SIZE = 50 // list_posts and list_guides both use row offsets.

internal data class PostsPage(val posts: List<HealthPost>, val next: Int?)

internal class PostsRepository(
    private val fetchPosts: suspend (String, Int) -> List<ReleaseDto?> = SupabasePostsSource::posts,
    private val fetchGuides: suspend (String, String, Int) -> List<ReleaseDto?> = SupabasePostsSource::guides,
    val now: () -> Instant = Instant::now,
) {
    suspend fun page(locale: String, offset: Int): PostsPage {
        val rows = fetchPosts(locale, offset)
        val posts = rows.mapNotNull { row ->
            if (row == null || row.kind != "POST" || row.guideId.isNullOrBlank() || row.body.text.isNullOrBlank() ||
                !row.isCurrent(locale)
            ) return@mapNotNull null
            HealthPost(row.id, row.guideId, row.topic, row.title, row.body.text, row.links(), row.expiry())
        }
        return PostsPage(posts, if (rows.size == PAGE_SIZE) offset + PAGE_SIZE else null)
    }

    // A standalone topic uses the first current release in server order (newest first).
    // A post may only open its own guide, even after a newer one is published.
    suspend fun guide(locale: String, topic: String, id: String?): HealthGuide? {
        var offset = 0
        do {
            val rows = fetchGuides(locale, topic, offset)
            for (match in rows) {
                if (match == null || match.kind != "GUIDE" || (id != null && match.id != id) ||
                    match.topic != topic || !match.isCurrent(locale)
                ) continue
                val items = match.body.items
                if (!match.hasValidItems()) continue
                return HealthGuide(
                    match.title, items.map { GuideItem(it.kind, it.instruction, it.title?.takeIf(String::isNotBlank)) },
                    match.links(), match.expiry(),
                )
            }
            offset += rows.size
        } while (rows.size == PAGE_SIZE)
        return null
    }

    private fun ReleaseDto.hasValidItems(): Boolean {
        val items = body.items
        if (items.isEmpty() || items.any { it.instruction.isBlank() || it.kind.isBlank() }) return false
        return when (topic) {
            "ADVICE" -> items.all { it.kind == "do" || it.kind == "avoid" }
            "MYTHS" -> items.size % 2 == 0 && (items.indices step 2).all {
                items[it].kind == "myth" && items[it + 1].kind == "fact"
            }
            else -> true
        }
    }

    private fun ReleaseDto.expiry() = validThrough?.let(Instant::parse)

    private fun ReleaseDto.links() = sources.map { HealthSource(it.title, it.url, it.section) }

    // The RPC already excludes withdrawn content and posts without a current linked guide.
    private fun ReleaseDto.isCurrent(language: String): Boolean {
        if (locale != language || id.isBlank() || topic.isBlank() || title.isBlank() ||
            reviewDate == null || publishedAt == null || sources.isEmpty()
        ) return false
        return try {
            LocalDate.parse(reviewDate)
            val current = now()
            Instant.parse(publishedAt) <= current && (expiry()?.let { it > current } ?: true) &&
                sources.all { source ->
                    val uri = URI.create(source.url)
                    uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null &&
                        source.title.isNotBlank() && source.section.isNotBlank()
                }
        } catch (_: DateTimeException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}
