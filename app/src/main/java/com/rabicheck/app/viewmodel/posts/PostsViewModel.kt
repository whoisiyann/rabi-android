package com.rabicheck.app.viewmodel.posts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.HealthGuide
import com.rabicheck.app.data.model.HealthPost
import com.rabicheck.app.data.repository.PostsRepository
import java.io.IOException
import java.time.Duration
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

    fun refresh(language: String, restore: Boolean = false) {
        val pages = if (restore && language == locale) loadedPages.coerceAtLeast(1) else 1
        locale = language
        request?.cancel()
        expiry?.cancel()
        mutableState.value = PostsState()
        load(0, pages)
    }

    fun more() {
        val current = state.value
        if (!current.loading) current.next?.let(::load)
    }

    private fun load(offset: Int, pages: Int = 1) {
        mutableState.update { it.copy(loading = true, failed = false) }
        request = viewModelScope.launch {
            try {
                var cursor: Int? = offset
                val fresh = mutableListOf<HealthPost>()
                var count = 0
                while (cursor != null && count < pages) {
                    val page = repository.page(locale, cursor)
                    ensureActive()
                    fresh.addAll(page.posts)
                    cursor = page.next
                    count++
                }
                loadedPages = if (offset == 0) count else loadedPages + count
                mutableState.update {
                    PostsState((it.posts + fresh).distinctBy(HealthPost::id), cursor)
                }
                watchExpiry()
            } catch (_: IOException) {
                ensureActive()
                mutableState.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    private fun watchExpiry() {
        expiry?.cancel()
        expiry = viewModelScope.launch {
            while (true) {
                val due = state.value.posts.mapNotNull { it.expires }.minOrNull() ?: break
                delay(Duration.between(repository.now(), due).toMillis().coerceAtLeast(1))
                val now = repository.now()
                mutableState.update { state ->
                    val current = state.posts.filter { it.expires == null || it.expires > now }
                    // The RPC removes expired rows too, shifting the following page left.
                    val removed = state.posts.size - current.size
                    state.copy(posts = current, next = state.next?.minus(removed)?.coerceAtLeast(0))
                }
            }
        }
    }

    suspend fun guide(language: String, topic: String, id: String) = repository.guide(language, topic, id)

    // Recheck withdrawals while visible. The Fragment cancels the flow when it stops.
    fun reader(language: String, topic: String, id: String?) = flow<ReaderState> {
        emit(ReaderState.Loading)
        var expiryBudget: Long? = null
        while (true) {
            val release = try {
                val budget = expiryBudget
                if (budget == null) repository.guide(language, topic, id)
                else withTimeoutOrNull(budget) { repository.guide(language, topic, id) }
            } catch (_: IOException) {
                emit(ReaderState.Offline)
                return@flow
            } ?: break
            emit(ReaderState.Ready(release))
            val remaining = release.expires?.let { Duration.between(repository.now(), it).toMillis() }
            if (remaining != null && remaining <= GUIDE_REFRESH_MS) {
                delay(remaining)
                break
            }
            delay(GUIDE_REFRESH_MS)
            expiryBudget = release.expires?.let { Duration.between(repository.now(), it).toMillis() }
        }
        emit(ReaderState.Missing)
    }.distinctUntilChanged()
}
