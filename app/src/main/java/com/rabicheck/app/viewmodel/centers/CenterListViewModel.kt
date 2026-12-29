package com.rabicheck.app.viewmodel.centers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterStatus
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.model.VaccineStatus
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

internal data class ClinicDetails(val center: Center, val status: CenterStatus, val stale: Boolean) {
    val phone = if (stale) null else center.phone
    val showSummary = !stale && center.type == CenterType.ABTC && center.eligible &&
        status.open != false && status.report?.status == VaccineStatus.AVAILABLE
}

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
    val details: ClinicDetails? = null,
) {
    val pins: List<Center>
        // Get visible map pins
        get() {
            if (stale) return emptyList()

            val visiblePins = mutableListOf<Center>()
            for (row in rows) {
                if (row.center.point != null) {
                    visiblePins.add(row.center)
                }
            }
            return visiblePins
        }
}

internal class CenterListViewModel(
    private val load: suspend () -> List<Center> = CenterRepository()::load,
    private val now: () -> Instant = Instant::now,
) : ViewModel() {
    private val current = MutableStateFlow(CenterListState())
    val state = current.asStateFlow()
    private var directory = emptyList<Center>()
    private var savedTown: Town? = null
    private var detailId: String? = null
    private var request: Job? = null

    // Open clinic directory
    fun open(home: Town?) {
        detailId = null
        syncHome(home)
        refresh()
    }

    // Restore selected clinic
    fun openDetails(id: String) {
        detailId = id
        select(id)
        refresh()
    }

    // Apply saved town changes
    fun syncHome(home: Town?) {
        if (home != savedTown) {
            savedTown = home
            chooseTown(home)
        }
    }

    // Reload clinic list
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

    // Search clinics and towns
    fun search(text: String) {
        render(current.value.copy(query = text))
    }

    // Filter by town
    fun chooseTown(town: Town?) {
        render(current.value.copy(town = town))
    }

    // Toggle clinic type
    fun toggleType(type: CenterType) {
        val filters = current.value
        val selectedType = if (type == filters.type) null else type
        render(filters.copy(type = selectedType))
    }

    // Toggle hours filter
    fun toggleOpen() {
        val filters = current.value
        render(filters.copy(openOnly = !filters.openOnly))
    }

    // Select visible clinic
    fun select(id: String) {
        render(current.value.copy(selectedId = id))
    }

    // Switch map view
    fun showMap(show: Boolean) {
        current.value = current.value.copy(mapMode = show)
    }

    // Select visible pin
    fun selectPin(id: String) {
        val visible = current.value.pins.any { center -> center.id == id }
        if (visible) select(id)
    }

    // Clear clinic filters
    fun clear() {
        val cleared = current.value.copy(
            query = "",
            town = null,
            type = null,
            openOnly = false,
        )
        render(cleared)
    }

    // Refresh clinic status
    fun tick() = render(current.value)

    // Schedule clinic updates
    suspend fun watchTime(): Unit = state.collectLatest { snapshot ->
        while (true) {
            val waitMs = nextUpdateDelay(snapshot)
            delay(waitMs)
            tick()
        }
    }

    // Calculate next update
    private fun nextUpdateDelay(snapshot: CenterListState): Long {
        val nowMs = now().toEpochMilli()
        // Check hours every minute
        val untilNextMinute = 60_000 - nowMs % 60_000

        // Reports may expire sooner
        val expirations = snapshot.rows.mapNotNull { it.status.report?.expiresAt } +
            listOfNotNull(snapshot.details?.status?.report?.expiresAt)
        val nextExpiry = expirations.minOrNull() ?: return untilNextMinute
        val untilExpiry = nextExpiry.toEpochMilli() - nowMs
        return minOf(untilNextMinute, untilExpiry.coerceAtLeast(1))
    }

    // Update filtered clinics
    private fun render(input: CenterListState) {
        val time = now()
        val query = input.query.trim()
        val rows = mutableListOf<CenterRow>()
        var visibleSelection: String? = null
        var details: ClinicDetails? = null
        for (center in directory) {
            // Details survive filter changes
            if (center.id == detailId) {
                val status = if (input.failed) CenterStatus() else center.statusAt(time)
                details = ClinicDetails(center, status, input.failed)
            }
            if (input.town != null && center.town.id != input.town.id) continue
            if (input.type != null && center.type != input.type) continue
            if (!matchesSearch(center, query)) continue

            val status = if (input.failed) CenterStatus() else center.statusAt(time)
            if (input.openOnly && status.open != true) continue

            val expanded = center.id == input.selectedId
            if (expanded) visibleSelection = center.id
            rows.add(CenterRow(center, status, expanded))
        }

        current.value = input.copy(
            rows = rows,
            details = details,
            selectedId = visibleSelection,
            stale = input.failed && directory.isNotEmpty(),
            noMatches = rows.isEmpty() && directory.isNotEmpty(),
        )
    }

    // Match clinic or town
    private fun matchesSearch(center: Center, query: String): Boolean {
        if (center.name.contains(query, ignoreCase = true)) return true
        return center.town.name.contains(query, ignoreCase = true)
    }
}
