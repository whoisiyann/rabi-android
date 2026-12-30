package com.rabicheck.app.viewmodel.centers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterStatus
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.RoadRoute
import com.rabicheck.app.data.model.distanceMeters
import com.rabicheck.app.data.remote.OsrmClient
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

internal data class CenterRow(
    val center: Center,
    val status: CenterStatus,
    val expanded: Boolean,
    val meters: Double? = null,
    val nearest: Boolean = false,
    val stale: Boolean = false,
)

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
    val trip: TripState = TripState(),
    val focusUser: Boolean = false,
    val focusChange: Int = 0,
) {
    val nearestId get() = rows.firstOrNull { it.meters != null }?.center?.id
    val selectedRow get() = rows.find { it.expanded && !stale }

    val pins: List<Center>
        // Visible clinic pins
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
    private val route: suspend (ClinicPoint, ClinicPoint) -> RoadRoute = OsrmClient()::route,
) : ViewModel() {
    private val current = MutableStateFlow(CenterListState())
    val state = current.asStateFlow()
    private var directory = emptyList<Center>()
    private var savedTown: Town? = null
    private var detailId: String? = null
    private var request: Job? = null
    private var routeRequest: Job? = null

    // Clinic directory entry
    fun open(home: Town?) {
        detailId = null
        syncHome(home)
        refresh()
    }

    // Selected clinic restoration
    fun openDetails(id: String) {
        detailId = id
        select(id)
        refresh()
    }

    // Saved town synchronization
    fun syncHome(home: Town?) {
        if (home != savedTown) {
            savedTown = home
            chooseTown(home)
        }
    }

    // Clinic directory refresh
    fun refresh() {
        if (request?.isActive == true) return
        render(current.value.copy(loading = true))
        request = viewModelScope.launch {
            try {
                directory = load()
                render(current.value.copy(loading = false, failed = false))
                // Use location received during refresh
                checkRoute()
            } catch (_: IOException) {
                render(current.value.copy(loading = false, failed = true))
            }
        }
    }

    // Clinic and town search
    fun search(text: String) {
        render(current.value.copy(query = text))
    }

    // Town filter selection
    fun chooseTown(town: Town?) {
        render(current.value.copy(town = town))
    }

    // Clinic type filter
    fun toggleType(type: CenterType) {
        val filters = current.value
        val selectedType = if (type == filters.type) null else type
        render(filters.copy(type = selectedType))
    }

    // Open hours filter
    fun toggleOpen() {
        val filters = current.value
        render(filters.copy(openOnly = !filters.openOnly))
    }

    // Visible clinic selection
    fun select(id: String) {
        render(current.value.copy(selectedId = id))
    }

    // Map view toggle
    fun showMap(show: Boolean) {
        if (!show) clearRoute()
        current.value = current.value.copy(mapMode = show)
    }

    // Open the selected map card
    fun showResult(id: String) {
        if (current.value.pins.none { it.id == id }) return
        select(id)
        val screen = current.value
        current.value = screen.copy(mapMode = true, focusUser = false, focusChange = screen.focusChange + 1)
    }

    // Find nearby clinics on request
    fun locate() {
        val screen = current.value
        if (screen.trip.position != null && screen.trip.tracking) {
            current.value = screen.copy(focusUser = true, focusChange = screen.focusChange + 1)
        } else {
            render(screen.copy(trip = TripState(LocationStatus.REQUEST), focusUser = true))
        }
    }

    // Start only after sharing approval
    fun startDirections(clinic: Center) {
        val screen = current.value
        if (screen.loading || clinic !in screen.pins) return
        routeRequest?.cancel()
        val trip = TripState(LocationStatus.REQUEST, destination = clinic)
        render(screen.copy(mapMode = true, selectedId = clinic.id, trip = trip, focusUser = false))
    }

    // Explain why location is missing
    fun locationStatus(status: LocationStatus) {
        val screen = current.value
        routeRequest?.cancel()
        render(screen.copy(trip = TripState(status, destination = screen.trip.destination)))
    }

    // Remove location when leaving Centers
    fun stopLocation() {
        routeRequest?.cancel()
        render(current.value.copy(trip = TripState(), focusUser = false))
    }

    // Stop sending location updates
    fun clearRoute() {
        if (current.value.trip.destination != null) stopLocation()
    }

    // Update distances and check the road
    fun onPosition(point: ClinicPoint, accuracy: Double, precise: Boolean) {
        val screen = current.value
        val trip = screen.trip
        if (!trip.tracking && trip.status != LocationStatus.REQUEST) return
        val status = when {
            !precise -> LocationStatus.APPROXIMATE
            trip.status == LocationStatus.ROUTING -> LocationStatus.ROUTING
            else -> LocationStatus.READY
        }
        val updated = if (precise) {
            trip.copy(position = point, status = status, accuracy = accuracy)
        } else {
            routeRequest?.cancel()
            TripState(status, point, trip.destination)
        }
        render(screen.copy(trip = updated))
        checkRoute()
    }

    // Check the latest clinic and location
    private fun checkRoute() {
        val screen = current.value
        if (screen.loading || !screen.trip.needsRoute()) return
        val start = screen.trip.position ?: return
        val end = screen.trip.destination?.point ?: return
        val trip = screen.trip.copy(status = LocationStatus.ROUTING, lastStart = start, road = null)
        current.value = screen.copy(trip = trip)
        routeRequest = viewModelScope.launch {
            val road = try {
                route(start, end)
            } catch (_: IOException) {
                null
            }
            val latest = current.value
            if (latest.trip.status != LocationStatus.ROUTING || latest.trip.destination != trip.destination) return@launch
            val status = if (road == null) LocationStatus.FAILED else LocationStatus.READY
            current.value = latest.copy(trip = latest.trip.copy(status = status, road = road))
        }
    }

    // Visible pin selection
    fun selectPin(id: String) {
        val visible = current.value.pins.any { center -> center.id == id }
        if (visible) select(id)
    }

    // Clinic filter reset
    fun clear() {
        val cleared = current.value.copy(
            query = "",
            town = null,
            type = null,
            openOnly = false,
        )
        render(cleared)
    }

    // Clinic status update
    fun tick() = render(current.value)

    // Clinic update schedule
    suspend fun watchTime(): Unit = state.collectLatest { snapshot ->
        while (true) {
            val waitMs = nextUpdateDelay(snapshot)
            delay(waitMs)
            tick()
        }
    }

    // Next update delay
    private fun nextUpdateDelay(snapshot: CenterListState): Long {
        val nowMs = now().toEpochMilli()
        // Next minute boundary
        val untilNextMinute = 60_000 - nowMs % 60_000

        // Next report expiry
        val expirations = snapshot.rows.mapNotNull { it.status.report?.expiresAt } +
            listOfNotNull(snapshot.details?.status?.report?.expiresAt)
        val nextExpiry = expirations.minOrNull() ?: return untilNextMinute
        val untilExpiry = nextExpiry.toEpochMilli() - nowMs
        return minOf(untilNextMinute, untilExpiry.coerceAtLeast(1))
    }

    // Filtered clinic results
    private fun render(input: CenterListState) {
        val time = now()
        val query = input.query.trim()
        val rows = mutableListOf<CenterRow>()
        val selectedId = detailId ?: input.selectedId
        var visibleSelection: String? = null
        var details: ClinicDetails? = null
        for (center in directory) {
            // Details across filters
            if (center.id == detailId) {
                val status = if (input.failed) CenterStatus() else center.statusAt(time)
                details = ClinicDetails(center, status, input.failed)
            }
            if (input.town != null && center.town.id != input.town.id) continue
            val privateClinic = input.type == CenterType.ABTC && center.type == CenterType.PRIVATE_ABC
            if (input.type != null && center.type != input.type && !privateClinic) continue
            if (!matchesSearch(center, query)) continue

            val status = if (input.failed) CenterStatus() else center.statusAt(time)
            if (input.openOnly && status.open != true) continue

            val expanded = center.id == selectedId
            if (expanded) visibleSelection = center.id
            val here = input.trip.position
            val meters = if (here != null && center.point != null && !input.failed) {
                distanceMeters(here, center.point)
            } else null
            rows.add(CenterRow(center, status, expanded, meters, stale = input.failed))
        }

        if (input.trip.position != null) {
            rows.sortBy { it.meters ?: Double.MAX_VALUE }
            if (rows.firstOrNull()?.meters != null) rows[0] = rows.first().copy(nearest = true)
        }
        var trip = input.trip
        val destination = trip.destination
        if (destination != null && (input.failed || destination.id != visibleSelection || destination !in directory)) {
            routeRequest?.cancel()
            trip = TripState()
        }

        current.value = input.copy(
            trip = trip,
            rows = rows,
            details = details,
            selectedId = visibleSelection,
            stale = input.failed && directory.isNotEmpty(),
            noMatches = rows.isEmpty() && directory.isNotEmpty(),
        )
    }

    // Search names and street addresses
    private fun matchesSearch(center: Center, query: String): Boolean {
        if (center.name.contains(query, ignoreCase = true)) return true
        if (center.town.name.contains(query, ignoreCase = true)) return true
        return center.address.contains(query, ignoreCase = true)
    }
}
