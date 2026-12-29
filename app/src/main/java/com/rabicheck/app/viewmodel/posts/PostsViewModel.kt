package com.rabicheck.app.viewmodel.posts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.HealthGuide
import com.rabicheck.app.data.model.HealthPost
import com.rabicheck.app.data.repository.PostsRepository
import java.io.IOException
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val GUIDE_REFRESH_MS = 60_000L

internal sealed interface ReaderState {
    data object Loading : ReaderState
    data object Offline : ReaderState
    data object Missing : ReaderState
    data class Ready(val guide: HealthGuide) : ReaderState
}

internal data class PostsState(
    val posts: List<HealthPost> = emptyList(),
    val next: Int? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

internal class PostsViewModel(private val repository: PostsRepository = PostsRepository()) : ViewModel() {
    private val mutableState = MutableStateFlow(PostsState())
    val state = mutableState.asStateFlow()
    private var request: Job? = null
    private var expiry: Job? = null
    private var locale = ""
    private var loadedPages = 0

    // Reload published posts
    fun refresh(language: String, restore: Boolean = false) {
        val pages = if (restore && language == locale) {
            loadedPages.coerceAtLeast(1)
        } else {
            1
        }
        locale = language
        request?.cancel()
        expiry?.cancel()
        mutableState.value = PostsState()
        load(0, pages)
    }

    // Load more posts
    fun more() {
        val current = state.value
        if (current.loading) return
        val nextOffset = current.next ?: return
        load(nextOffset)
    }

    // Load requested pages
    private fun load(offset: Int, pages: Int = 1) {
        mutableState.update { current -> current.copy(loading = true, failed = false) }
        request = viewModelScope.launch {
            try {
                var nextOffset: Int? = offset
                val newPosts = mutableListOf<HealthPost>()
                var pageCount = 0
                while (nextOffset != null && pageCount < pages) {
                    val page = repository.page(locale, nextOffset)
                    ensureActive()
                    newPosts.addAll(page.posts)
                    nextOffset = page.next
                    pageCount++
                }

                loadedPages = if (offset == 0) pageCount else loadedPages + pageCount
                mutableState.update { current ->
                    val combined = current.posts + newPosts
                    val uniquePosts = combined.distinctBy { post -> post.id }
                    PostsState(posts = uniquePosts, next = nextOffset)
                }
                watchExpiry()
            } catch (_: IOException) {
                ensureActive()
                mutableState.update { current -> current.copy(loading = false, failed = true) }
            }
        }
    }

    // Watch post expiration
    private fun watchExpiry() {
        expiry?.cancel()
        expiry = viewModelScope.launch {
            while (true) {
                val expirations = state.value.posts.mapNotNull { post -> post.expires }
                val nextExpiry = expirations.minOrNull() ?: break
                val waitMs = Duration.between(repository.now(), nextExpiry).toMillis()
                delay(waitMs.coerceAtLeast(1))

                val now = repository.now()
                mutableState.update { current ->
                    removeExpiredPosts(current, now)
                }
            }
        }
    }

    // Remove expired posts
    private fun removeExpiredPosts(current: PostsState, now: Instant): PostsState {
        val remaining = current.posts.filter { post ->
            post.expires == null || post.expires > now
        }

        // Expired posts shift pages
        val removed = current.posts.size - remaining.size
        val nextOffset = if (current.next == null) {
            null
        } else {
            (current.next - removed).coerceAtLeast(0)
        }
        return current.copy(posts = remaining, next = nextOffset)
    }

    // Get linked guide
    suspend fun guide(language: String, topic: String, id: String) =
        repository.guide(language, topic, id)

    // Check for withdrawn guides
    fun reader(language: String, topic: String, id: String?) = flow<ReaderState> {
        emit(ReaderState.Loading)
        var refreshTimeoutMs: Long? = null
        // Stop when hidden
        while (true) {
            val release = try {
                if (refreshTimeoutMs == null) {
                    repository.guide(language, topic, id)
                } else {
                    withTimeoutOrNull(refreshTimeoutMs) {
                        repository.guide(language, topic, id)
                    }
                }
            } catch (_: IOException) {
                emit(ReaderState.Offline)
                return@flow
            }
            if (release == null) break
            emit(ReaderState.Ready(release))

            val remainingMs = timeUntilExpiry(release)
            if (remainingMs != null && remainingMs <= GUIDE_REFRESH_MS) {
                delay(remainingMs)
                break
            }
            delay(GUIDE_REFRESH_MS)
            refreshTimeoutMs = timeUntilExpiry(release)
        }
        emit(ReaderState.Missing)
    }.distinctUntilChanged()

    // Time before guide expires
    private fun timeUntilExpiry(guide: HealthGuide): Long? {
        val expires = guide.expires ?: return null
        return Duration.between(repository.now(), expires).toMillis()
    }
}
