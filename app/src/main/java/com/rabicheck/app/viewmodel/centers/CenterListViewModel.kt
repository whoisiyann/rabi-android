package com.rabicheck.app.viewmodel.centers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterStatus
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.repository.CenterRepository
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

internal data class CenterRow(val center: Center, val status: CenterStatus, val expanded: Boolean)

internal data class CenterListState(
    val town: Town? = null,
    val query: String = "",
    val type: CenterType? = null,
    val openOnly: Boolean = false,
    val selectedId: String? = null,
    val mapMode: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val stale: Boolean = false,
    val noMatches: Boolean = false,
    val rows: List<CenterRow> = emptyList(),
) {
    val pins: List<Center>
        get() = if (stale) emptyList() else rows.mapNotNull { row -> row.center.takeIf { it.point != null } }
}

internal class CenterListViewModel(
    private val load: suspend () -> List<Center> = CenterRepository()::load,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val current = MutableStateFlow(CenterListState())
    val state = current.asStateFlow()
    private var directory = emptyList<Center>()
    private var savedTown: Town? = null
    private var request: Job? = null

    fun open(home: Town?) {
        syncHome(home)
        refresh()
    }

    fun syncHome(home: Town?) {
        if (home != savedTown) {
            savedTown = home
            chooseTown(home)
        }
    }

    fun refresh() {
        if (request?.isActive == true) return
        render(current.value.copy(loading = true))
        request = viewModelScope.launch {
            try {
                directory = load()
                render(current.value.copy(loading = false, failed = false))
            } catch (_: IOException) {
                render(current.value.copy(loading = false, failed = true))
            }
        }
    }

    fun search(text: String) = render(current.value.copy(query = text))
    fun chooseTown(town: Town?) = render(current.value.copy(town = town))
    fun toggleType(type: CenterType) = render(current.value.copy(type = type.takeUnless { it == current.value.type }))
    fun toggleOpen() = render(current.value.copy(openOnly = !current.value.openOnly))
    fun select(id: String) = render(current.value.copy(selectedId = id.takeUnless { it == current.value.selectedId }))
    fun showMap(show: Boolean) { current.value = current.value.copy(mapMode = show) }
    fun selectPin(id: String) {
        if (current.value.pins.any { it.id == id }) render(current.value.copy(selectedId = id))
    }
    fun clear() = render(current.value.copy(query = "", town = null, type = null, openOnly = false))
    fun tick() = render(current.value)

    // Opening hours change on minute boundaries. Reports can expire between them.
    suspend fun watchTime(): Unit = state.collectLatest { snapshot ->
        while (true) {
            val millis = now().toEpochMilli()
            val nextMinute = 60_000 - millis % 60_000
            val expiry = snapshot.rows.mapNotNull { it.status.report?.expiresAt }.minOrNull()
            val remaining = expiry?.toEpochMilli()?.minus(millis) ?: nextMinute
            delay(minOf(nextMinute, remaining.coerceAtLeast(1)))
            tick()
        }
    }

    private fun render(input: CenterListState) {
        val time = now()
        val query = input.query.trim()
        val rows = directory.mapNotNull { center ->
            if (input.town != null && center.town.id != input.town.id) return@mapNotNull null
            if (input.type != null && center.type != input.type) return@mapNotNull null
            if (!center.name.contains(query, true) && !center.town.name.contains(query, true)) return@mapNotNull null
            val status = if (input.failed) CenterStatus() else center.statusAt(time)
            if (input.openOnly && status.open != true) return@mapNotNull null
            CenterRow(center, status, center.id == input.selectedId)
        }
        current.value = input.copy(
            rows = rows,
            selectedId = rows.find { it.expanded }?.center?.id,
            stale = input.failed && directory.isNotEmpty(),
            noMatches = rows.isEmpty() && directory.isNotEmpty(),
        )
    }
}
