package com.rabicheck.app.viewmodel.centers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterStatus
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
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

internal enum class CameraMode { BROWSE, AUTO, RECENTER }

internal data class CenterListState(
    val town: Town? = null,
    val query: String = "",
    val type: CenterType? = null,
    val openOnly: Boolean = false,
    val allDay: Boolean = false,
    val missingTown: Boolean = false,
    val overview: Boolean = false,
    val mappedTowns: Map<Town, Int> = emptyMap(),
    val returnToList: Boolean = false,
    val selectedId: String? = null,
    val mapMode: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val stale: Boolean = false,
    val noMatches: Boolean = false,
    val rows: List<CenterRow> = emptyList(),
    val details: ClinicDetails? = null,
    val trip: TripState = TripState(),
    val camera: CameraMode = CameraMode.BROWSE,
    val focusChange: Int = 0,
) {
    val filtered get() = query.isNotBlank() || type != null || town != null || openOnly || allDay
    val focusUser get() = camera == CameraMode.RECENTER ||
        (camera == CameraMode.AUTO && !filtered && trip.position?.let(Pangasinan::contains) == true)
    val mapTown get() = town ?: mappedTowns.keys.find { it.name == "Dagupan City" } ?: mappedTowns.keys.firstOrNull()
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
    private var reportsUnavailable = false
    private var savedTown: Town? = null
    private var detailId: String? = null
    private var request: Job? = null
    private var routeRequest: Job? = null

    // Clinic directory entry
    fun open(home: Town?) {
        syncHome(home)
        refresh()
    }

    // Selected clinic restoration
    fun openDetails(id: String) {
        detailId = id
        select(id)
        refresh()
    }

    fun closeDetails(id: String) {
        if (detailId != id) return
        detailId = null
        current.value = current.value.copy(details = null)
    }

    // Poll only while Centers is visible
    suspend fun watchReports() {
        while (true) {
            delay(60_000)
            if (request?.isActive == true || directory.none { it.verifiedAt != null }) continue
            val lastRefresh = request
            val updated = try {
                load()
            } catch (_: IOException) {
                null
            }
            // A manual refresh takes precedence, even when it finishes first.
            if (lastRefresh !== request) continue
            reportsUnavailable = updated == null
            if (updated != null) directory = updated
            render(current.value.copy(failed = updated == null && current.value.failed))
        }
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
                reportsUnavailable = false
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

    // Filter published all day schedules
    fun toggleAllDay() {
        render(current.value.copy(allDay = !current.value.allDay))
    }

    // Visible clinic selection
    fun select(id: String) {
        render(current.value.copy(selectedId = id))
    }

    // Map view toggle
    fun showMap(show: Boolean) {
        if (!show) clearRoute()
        render(current.value.copy(mapMode = show, overview = false,
            camera = if (show && !current.value.filtered && current.value.selectedId == null) CameraMode.AUTO else CameraMode.BROWSE,
            returnToList = false))
    }

    // Open the selected map card
    fun showResult(id: String) {
        if (current.value.rows.none { it.center.id == id && !it.stale }) return
        select(id)
        val screen = current.value
        current.value = screen.copy(mapMode = true, camera = CameraMode.BROWSE, overview = false,
            returnToList = screen.returnToList || !screen.mapMode, focusChange = screen.focusChange + 1)
    }

    // Zoom out without losing filters
    fun overview(show: Boolean) {
        clearRoute()
        val screen = current.value
        render(screen.copy(overview = show, camera = CameraMode.BROWSE, selectedId = null,
            returnToList = false, focusChange = screen.focusChange + 1))
    }

    // Return to the previous map
    fun backFromMap() {
        val screen = current.value
        when {
            screen.trip.destination != null -> clearRoute()
            screen.camera == CameraMode.RECENTER -> render(screen.copy(camera = CameraMode.BROWSE, focusChange = screen.focusChange + 1))
            screen.returnToList -> showMap(false)
            screen.selectedRow != null || screen.overview -> overview(false)
            else -> showMap(false)
        }
    }

    fun followRoad() {
        val screen = current.value
        if (screen.trip.road == null) return
        current.value = screen.copy(trip = screen.trip.copy(following = true), camera = CameraMode.RECENTER,
            focusChange = screen.focusChange + 1)
    }

    // Browse another mapped town
    fun browseTown(town: Town?) {
        clearRoute()
        val screen = current.value
        render(screen.copy(town = town, selectedId = null, overview = false, camera = CameraMode.BROWSE,
            returnToList = false, focusChange = screen.focusChange + 1))
    }

    fun findAlternatives() {
        clear()
        showMap(false)
        locate()
    }

    // Find nearby clinics on request
    fun locate(focus: Boolean = true) {
        val screen = current.value
        val next = if (focus) screen.copy(camera = CameraMode.RECENTER, overview = false,
            focusChange = screen.focusChange + 1) else screen
        val trip = screen.trip
        if (trip.tracking && trip.status != LocationStatus.UNAVAILABLE) {
            current.value = next
            return
        }
        render(next.copy(trip = TripState(LocationStatus.REQUEST, destination = trip.destination)))
    }

    // Keep tracking after manual panning
    fun pauseCamera() {
        val screen = current.value
        if (screen.camera != CameraMode.BROWSE) current.value = screen.copy(camera = CameraMode.BROWSE)
    }

    // Start only after sharing approval
    fun startDirections(clinic: Center) {
        val screen = current.value
        if (screen.loading || clinic !in screen.pins) return
        routeRequest?.cancel()
        val trip = TripState(LocationStatus.REQUEST, destination = clinic)
        render(screen.copy(mapMode = true, selectedId = clinic.id, trip = trip, camera = CameraMode.BROWSE))
    }

    // Explain why location is missing
    fun locationStatus(status: LocationStatus, focus: Boolean = current.value.camera == CameraMode.RECENTER) {
        val screen = current.value
        routeRequest?.cancel()
        render(screen.copy(trip = TripState(status, destination = screen.trip.destination),
            camera = if (focus) CameraMode.RECENTER else screen.camera, overview = !focus && screen.overview))
    }

    // Remove location when leaving Centers
    fun stopLocation() {
        routeRequest?.cancel()
        val screen = current.value
        val camera = if (screen.mapMode && screen.trip.destination == null) screen.camera else CameraMode.BROWSE
        render(screen.copy(trip = TripState(), camera = camera, focusChange = screen.focusChange + 1))
    }

    // Stop sending location updates
    fun clearRoute() {
        if (current.value.trip.destination != null) stopLocation()
    }

    // Update distances and check the road
    fun onPosition(point: ClinicPoint, accuracy: Double, precise: Boolean, course: Float? = null) {
        val screen = current.value
        val trip = screen.trip
        if (!trip.tracking && trip.status != LocationStatus.REQUEST) return
        val status = when {
            !precise -> LocationStatus.APPROXIMATE
            trip.status == LocationStatus.ROUTING -> LocationStatus.ROUTING
            else -> LocationStatus.READY
        }
        val updated = if (precise) {
            trip.copy(position = point, status = status, accuracy = accuracy, course = course)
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
            if (latest.trip.status != LocationStatus.ROUTING ||
                latest.trip.destination?.id != trip.destination?.id || latest.trip.destination?.point != end
            ) return@launch
            val status = if (road == null) LocationStatus.FAILED else LocationStatus.READY
            current.value = latest.copy(trip = latest.trip.copy(status = status, road = road,
                following = road != null && latest.trip.following))
        }
    }

    // Visible pin selection
    fun selectPin(id: String) {
        val visible = current.value.pins.any { center -> center.id == id }
        if (visible) showResult(id)
    }

    // Clinic filter reset
    fun clear() {
        val cleared = current.value.copy(
            query = "",
            town = null,
            type = null,
            openOnly = false,
            allDay = false,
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
        val mapped = mutableMapOf<Town, Int>()
        for (center in directory) {
            // Keep directions active if only the report refresh failed.
            val status = when {
                input.failed -> CenterStatus(reportUnavailable = true)
                reportsUnavailable && center.verifiedAt != null ->
                    CenterStatus(open = center.statusAt(time).open, reportUnavailable = true)
                else -> center.statusAt(time)
            }
            if (center.id == detailId) {
                details = ClinicDetails(center, status, input.failed)
            }
            val privateClinic = input.type == CenterType.ABTC && center.type == CenterType.PRIVATE_ABC
            if (input.type != null && center.type != input.type && !privateClinic) continue
            if (!matchesSearch(center, query)) continue

            if (input.openOnly && status.open != true) continue

            if (input.allDay && !center.isAllDay()) continue
            if (center.point != null && !input.failed) mapped[center.town] = mapped.getOrDefault(center.town, 0) + 1
            if (input.town != null && center.town.id != input.town.id) continue

            val expanded = center.id == selectedId
            if (expanded) visibleSelection = center.id
            val here = input.trip.position
            val meters = if (here != null && center.point != null && !input.failed) {
                distanceMeters(here, center.point)
            } else null
            rows.add(CenterRow(center, status, expanded, meters, stale = input.failed))
        }

        rows.sortWith(compareBy({ it.center.town.name }, { it.center.name }))
        if (input.trip.position != null) {
            rows.sortBy { it.meters ?: Double.MAX_VALUE }
            if (rows.firstOrNull()?.meters != null) rows[0] = rows.first().copy(nearest = true)
        }
        var trip = input.trip
        val destination = trip.destination
        if (destination != null) {
            // A stock update must not reset a trip to the same pin.
            val latest = rows.firstOrNull { it.expanded }?.center
            if (input.failed || latest?.id != destination.id || latest.point != destination.point) {
                routeRequest?.cancel()
                render(input.copy(trip = TripState(), camera = CameraMode.BROWSE))
                return
            }
            if (latest != destination) trip = trip.copy(destination = latest)
        }

        current.value = input.copy(
            trip = trip,
            rows = rows,
            mappedTowns = mapped,
            missingTown = !input.failed && directory.isNotEmpty() && input.town != null &&
                directory.none { it.town.id == input.town.id },
            details = details,
            selectedId = visibleSelection,
            stale = input.failed && directory.isNotEmpty(),
            noMatches = rows.isEmpty() && directory.isNotEmpty(),
        )
    }

    private fun Center.isAllDay(): Boolean {
        if (listing != null) return listing.hoursText == "24/7"
        return verifiedAt != null && hours.size == 7 && hours.values.all { it.singleOrNull() == 0 until 1440 }
    }

    // Search names and street addresses
    private fun matchesSearch(center: Center, query: String): Boolean {
        if (center.name.contains(query, ignoreCase = true)) return true
        if (center.town.name.contains(query, ignoreCase = true)) return true
        return center.address.contains(query, ignoreCase = true)
    }
}
