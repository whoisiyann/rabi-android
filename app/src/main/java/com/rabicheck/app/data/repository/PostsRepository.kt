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

private const val PAGE_SIZE = 50 // Both lists count rows

internal data class PostsPage(val posts: List<HealthPost>, val next: Int?)

internal class PostsRepository(
    private val fetchPosts: suspend (String, Int) -> List<ReleaseDto?> = SupabasePostsSource::posts,
    private val fetchGuides: suspend (String, String, Int) -> List<ReleaseDto?> = SupabasePostsSource::guides,
    val now: () -> Instant = Instant::now,
) {
    // Load current posts
    suspend fun page(locale: String, offset: Int): PostsPage {
        val rows = fetchPosts(locale, offset)
        val posts = mutableListOf<HealthPost>()
        for (row in rows) {
            if (row == null || row.kind != "POST") continue
            val guideId = row.guideId
            val text = row.body.text
            if (guideId.isNullOrBlank() || text.isNullOrBlank()) continue
            if (!row.isCurrent(locale)) continue

            val post = HealthPost(
                id = row.id,
                guideId = guideId,
                topic = row.topic,
                title = row.title,
                text = text,
                sources = row.links(),
                expires = row.expiry(),
            )
            posts.add(post)
        }

        val nextOffset = if (rows.size == PAGE_SIZE) offset + PAGE_SIZE else null
        return PostsPage(posts, nextOffset)
    }

    // Find matching guide
    suspend fun guide(locale: String, topic: String, id: String?): HealthGuide? {
        var offset = 0
        do {
            val rows = fetchGuides(locale, topic, offset)
            // Newest valid guide first
            for (row in rows) {
                if (row == null || row.kind != "GUIDE") continue
                // Posts keep linked guides
                if (id != null && row.id != id) continue
                if (row.topic != topic || !row.isCurrent(locale)) continue
                if (!row.hasValidItems()) continue
                return row.toGuide()
            }
            offset += rows.size
        } while (rows.size == PAGE_SIZE)
        return null
    }

    // Prepare guide steps
    private fun ReleaseDto.toGuide(): HealthGuide {
        val instructions = mutableListOf<GuideItem>()
        for (item in body.items) {
            val heading = if (item.title.isNullOrBlank()) null else item.title
            instructions.add(GuideItem(item.kind, item.instruction, heading))
        }
        return HealthGuide(title, instructions, links(), expiry())
    }

    // Check guide steps
    private fun ReleaseDto.hasValidItems(): Boolean {
        val items = body.items
        if (items.isEmpty()) return false
        for (item in items) {
            if (item.instruction.isBlank() || item.kind.isBlank()) return false
        }

        if (topic == "ADVICE") {
            return items.all { item -> item.kind == "do" || item.kind == "avoid" }
        }
        if (topic == "MYTHS") {
            if (items.size % 2 != 0) return false
            for (index in items.indices step 2) {
                val myth = items[index]
                val fact = items[index + 1]
                if (myth.kind != "myth" || fact.kind != "fact") return false
            }
        }
        return true
    }

    // Read expiration date
    private fun ReleaseDto.expiry(): Instant? {
        if (validThrough == null) return null
        return Instant.parse(validThrough)
    }

    // List content sources
    private fun ReleaseDto.links(): List<HealthSource> {
        return sources.map { source ->
            HealthSource(source.title, source.url, source.section)
        }
    }

    // Check published content
    private fun ReleaseDto.isCurrent(language: String): Boolean {
        // Database excludes withdrawn content
        // Posts require current guides
        if (locale != language || id.isBlank() || topic.isBlank() || title.isBlank()) return false
        if (reviewDate == null || publishedAt == null || sources.isEmpty()) return false

        try {
            LocalDate.parse(reviewDate)
            val current = now()
            val publicationTime = Instant.parse(publishedAt)
            if (publicationTime > current) return false

            val expiryTime = expiry()
            if (expiryTime != null && expiryTime <= current) return false

            return sources.all { source -> source.isValid() }
        } catch (_: DateTimeException) {
            return false
        } catch (_: IllegalArgumentException) {
            return false
        }
    }

    // Check source links
    private fun ReleaseDto.Source.isValid(): Boolean {
        val link = URI.create(url)
        if (link.scheme != "https" || link.host.isNullOrBlank()) return false
        if (link.userInfo != null) return false
        return title.isNotBlank() && section.isNotBlank()
    }
}
