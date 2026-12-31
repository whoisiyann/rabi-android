package com.rabicheck.app.viewmodel.centers

import com.rabicheck.app.MainDispatcherRule
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.model.RoadRoute
import com.rabicheck.app.data.model.VaccineReport
import com.rabicheck.app.data.model.VaccineStatus
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class CenterListViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private var now = Instant.parse("2026-12-28T00:00:00Z")
    private val north = Town("1", "North")
    private val south = Town("2", "South")
    private val first = Center("a", "Clinic A", CenterType.ABTC, north, "A", now,
        mapOf(DayOfWeek.MONDAY to listOf(480 until 600)), null)
    private var data = listOf(first, first.copy(id = "b", type = CenterType.RHU, name = "Clinic B",
        town = south, hours = emptyMap()))
    private var offline = false
    private val model = CenterListViewModel(
        load = { if (offline) throw IOException() else data },
        now = { now },
    )
    private val ui get() = model.state.value
    private val ids get() = ui.rows.map { it.center.id }
    private val pinIds get() = ui.pins.map { it.id }

    @Test fun mapFollowsFirstFixWithoutOverridingManualChoices() = runTest {
        val here = ClinicPoint(16.04, 120.34)
        data = listOf(first.copy(point = here))
        model.open(null)
        testScheduler.runCurrent()
        model.showMap(true)
        model.locate(focus = false)
        model.onPosition(here, 6.0, true)
        assertTrue(ui.focusUser)
        model.selectPin(first.id)
        model.onPosition(ClinicPoint(16.041, 120.34), 8.0, true)
        assertFalse(ui.focusUser)
        assertEquals(first.id, ui.selectedId)
        model.overview(true)
        model.locate()
        assertFalse(ui.overview)
        assertTrue(ui.focusUser)
        model.pauseCamera()
        model.onPosition(here, 5.0, true)
        assertFalse(ui.focusUser)
        model.showMap(false)
        model.chooseTown(north)
        model.showMap(true)
        assertFalse(ui.focusUser)
    }

    @Test fun lateFirstFixStillRecentersAfterTimeout() = runTest {
        model.showMap(true)
        model.locate()
        model.locationStatus(LocationStatus.FINDING)
        model.locationStatus(LocationStatus.UNAVAILABLE)
        val here = ClinicPoint(16.04, 120.34)
        model.onPosition(here, 12.0, true)
        assertEquals(here, ui.trip.position)
        assertTrue(ui.focusUser)
        assertEquals(LocationStatus.READY, ui.trip.status)
    }

    @Test fun panningPausesCameraButKeepsDistancesAndCanRecenter() = runTest {
        val here = ClinicPoint(16.04, 120.34)
        data = listOf(first.copy(point = here))
        model.open(north)
        testScheduler.runCurrent()
        model.showMap(true)
        model.locate()
        model.onPosition(here, 10.0, precise = true)
        assertTrue(ui.focusUser)
        model.pauseCamera()
        model.onPosition(ClinicPoint(16.041, 120.34), 10.0, precise = true)
        assertFalse(ui.focusUser)
        assertTrue(ui.trip.tracking)
        assertTrue(checkNotNull(ui.rows.single().meters) > 100)
        model.locate()
        assertTrue(ui.focusUser)
    }

    @Test fun mapPositionDoesNotStealSelectedClinicFocus() = runTest {
        val here = ClinicPoint(16.04, 120.34)
        data = listOf(first.copy(point = here))
        model.open(north)
        testScheduler.runCurrent()
        model.showResult(first.id)
        model.locate(focus = false)
        model.onPosition(here, 5.0, precise = true)
        assertFalse(ui.focusUser)
        assertEquals(first.id, ui.selectedRow?.center?.id)
        assertEquals(0.0, ui.selectedRow?.meters)
    }

    @Test fun nearestSortKeepsUnknownDistancesLast() = runTest {
        val here = ClinicPoint(16.04, 120.34)
        data = listOf(first, first.copy(id = "b", point = ClinicPoint(16.05, 120.35)),
            first.copy(id = "c", point = here))
        model.open(null)
        testScheduler.runCurrent()
        model.locate()
        model.onPosition(here, 500.0, precise = false)
        assertEquals(listOf("c", "b", "a"), ids)
        assertNull(ui.rows.last().meters)
        assertEquals("c", ui.nearestId)
        assertEquals(LocationStatus.APPROXIMATE, ui.trip.status)
        model.stopLocation()
        assertNull(ui.trip.position)
        assertEquals(listOf("a", "b", "c"), ids)
    }

    @Test fun routesNeedConfirmationAndStopAfterRemoval() = runTest {
        val here = ClinicPoint(16.04, 120.34)
        val end = ClinicPoint(16.05, 120.34)
        val clinic = first.copy(point = end)
        data = listOf(clinic)
        var calls = 0
        val screen = CenterListViewModel(load = { data }, route = { start, point ->
            calls++
            RoadRoute(listOf(start, point), 1500.0, 160.0)
        })
        screen.open(null)
        testScheduler.runCurrent()
        screen.showResult("a")
        screen.locate()
        screen.onPosition(here, 5.0, true)
        testScheduler.runCurrent()
        assertEquals(0, calls)
        screen.startDirections(clinic)
        screen.onPosition(here, 500.0, false)
        testScheduler.runCurrent()
        assertEquals(0, calls)
        screen.startDirections(clinic)
        screen.onPosition(here, 5.0, true)
        testScheduler.runCurrent()
        assertEquals(1, calls)
        screen.onPosition(ClinicPoint(16.045, 120.34), 6.0, true)
        testScheduler.runCurrent()
        assertEquals(1, calls)
        screen.onPosition(ClinicPoint(16.045, 120.35), 6.0, true)
        testScheduler.runCurrent()
        assertEquals(2, calls)
        assertNotNull(screen.state.value.trip.road)
        data = emptyList()
        screen.refresh()
        testScheduler.runCurrent()
        assertNull(screen.state.value.trip.road)
        assertNull(screen.state.value.trip.destination)
        screen.stopLocation()
        screen.onPosition(here, 5.0, true)
        testScheduler.runCurrent()
        assertNull(screen.state.value.trip.position)
        assertEquals(2, calls)
    }

    @Test fun stockUpdatesKeepTheRouteUntilTheDestinationMoves() = runTest {
        val clinic = first.copy(point = ClinicPoint(16.05, 120.35))
        data = listOf(clinic)
        val screen = CenterListViewModel(load = { if (offline) throw IOException() else data }, now = { now },
            route = { start, end -> RoadRoute(listOf(start, end), 1700.0, 180.0) })
        screen.open(null)
        backgroundScope.launch { screen.watchReports() }
        testScheduler.runCurrent()
        screen.startDirections(clinic)
        screen.onPosition(ClinicPoint(16.04, 120.34), 5.0, true)
        testScheduler.runCurrent()
        val road = requireNotNull(screen.state.value.trip.road)
        val report = VaccineReport(VaccineStatus.LIMITED, now, now.plusSeconds(3600))
        data = listOf(clinic.copy(vaccine = report))
        testScheduler.advanceTimeBy(60_001)
        assertEquals(road, screen.state.value.trip.road)
        assertEquals(report, screen.state.value.selectedRow?.status?.report)
        offline = true
        testScheduler.advanceTimeBy(60_001)
        assertEquals(road, screen.state.value.trip.road)
        assertNull(screen.state.value.selectedRow?.status?.report)
        offline = false
        data = listOf(clinic.copy(point = ClinicPoint(16.06, 120.35)))
        testScheduler.advanceTimeBy(60_001)
        assertNull(screen.state.value.trip.destination)
    }

    @Test fun firstLocationDuringRefreshStillStartsOneRoute() = runTest {
        val here = ClinicPoint(16.04, 120.34)
        val clinic = first.copy(point = ClinicPoint(16.05, 120.35))
        var calls = 0
        val screen = CenterListViewModel(load = { listOf(clinic) }, route = { start, end ->
            calls++
            RoadRoute(listOf(start, end), 1700.0, 180.0)
        })
        screen.open(null)
        testScheduler.runCurrent()
        screen.startDirections(clinic)
        screen.refresh()
        assertTrue(screen.state.value.loading)
        screen.onPosition(here, 5.0, precise = true)
        testScheduler.runCurrent()
        assertNotNull(screen.state.value.trip.road)
        screen.refresh()
        testScheduler.runCurrent()
        assertEquals(1, calls)
    }

    @Test fun addressSearchWorksOnTheMap() = runTest {
        data = listOf(first.copy(address = "Brgy. Bonuan, Road 3", point = ClinicPoint(16.04, 120.34)))
        model.open(null)
        testScheduler.runCurrent()
        model.showMap(true)
        model.search("BONUAN")
        assertEquals(listOf("a"), pinIds)
        model.search("road 3")
        assertEquals(listOf("a"), ids)
    }

    @Test fun changingAreaPreservesOtherFiltersAndOnlyVisibleSelections() = runTest {
        model.open(north)
        testScheduler.runCurrent()
        model.search("Clinic")
        model.toggleType(CenterType.ABTC)
        model.toggleOpen()
        model.showMap(true)
        model.select("a")
        model.chooseTown(null)
        assertEquals("a", ui.selectedId)
        model.chooseTown(south)
        model.open(north)
        testScheduler.runCurrent()
        assertEquals(south, ui.town)
        assertEquals("Clinic", ui.query)
        assertEquals(CenterType.ABTC, ui.type)
        assertTrue(ui.openOnly && ui.mapMode && ui.noMatches)
        assertNull(ui.selectedId)
        model.clear()
        assertTrue(ui.mapMode)
        assertEquals(listOf("a", "b"), ids)
    }

    @Test fun mapKeepsQueryAndSelectionAndCannotSelectHiddenPins() = runTest {
        data = listOf(first.copy(point = ClinicPoint(16.04, 120.34)), data.last())
        model.open(null)
        testScheduler.runCurrent()
        model.search("Clinic")
        model.select("a")
        model.showMap(true)
        assertTrue(ui.mapMode)
        assertEquals(listOf("a"), pinIds)
        assertEquals("a", ui.selectedId)
        model.selectPin("b")
        model.selectPin("a")
        assertEquals("a", ui.selectedId)
        model.showMap(false)
        assertEquals("Clinic", ui.query)
        assertTrue(ui.rows.first().expanded)
        assertEquals(listOf("a", "b"), ids)
        model.toggleType(CenterType.RHU)
        model.showMap(true)
        model.selectPin("a")
        assertNull(ui.selectedId)
        assertEquals(listOf("b"), ids)
        assertTrue(ui.pins.isEmpty())
        model.clear()
        assertTrue(ui.mapMode)
        model.selectPin("a")
        assertEquals("a", ui.selectedId)
    }

    @Test fun clearFiltersKeepsTheSelectedClinicWhenReturningToList() = runTest {
        data = listOf(first.copy(point = ClinicPoint(16.04, 120.34)), data.last())
        model.open(north)
        testScheduler.runCurrent()
        model.search("Clinic A")
        model.showMap(true)
        model.selectPin("a")
        model.clear()
        assertEquals("a", ui.selectedId)
        model.showMap(false)
        assertEquals(listOf("a", "b"), ids)
        assertTrue(ui.rows.first().expanded)
    }

    @Test fun failedRefreshSuppressesPinsAndWithdrawalClearsSelection() = runTest {
        data = listOf(first.copy(point = ClinicPoint(16.04, 120.34)))
        model.open(null)
        model.showMap(true)
        testScheduler.runCurrent()
        model.selectPin("a")
        offline = true
        model.refresh()
        testScheduler.runCurrent()
        assertTrue(ui.pins.isEmpty())
        assertEquals(listOf("a"), ids)
        offline = false
        data = emptyList()
        model.refresh()
        testScheduler.runCurrent()
        assertNull(ui.selectedId)
        assertTrue(ui.pins.isEmpty())
    }

    @Test fun combinesTownTypeAndTextAndKeepsLocalChangesUntilHomeChanges() = runTest {
        model.open(north)
        assertTrue(ui.loading)
        testScheduler.runCurrent()
        assertEquals(listOf("a"), ids)
        model.toggleType(CenterType.RHU)
        assertTrue(ui.noMatches)
        model.chooseTown(south)
        model.search("  iniC b ")
        assertEquals(listOf("b"), ids)
        model.search("OUTH")
        assertEquals(listOf("b"), ids)
        model.clear()
        model.open(north)
        testScheduler.runCurrent()
        assertNull(ui.town)
        assertEquals(listOf("a", "b"), ids)
        model.open(south)
        testScheduler.runCurrent()
        assertEquals(listOf("b"), ids)
    }

    @Test fun openNowExcludesUnknownAndDropsASelectionAtClosingTime() = runTest {
        model.open(null)
        testScheduler.runCurrent()
        model.toggleOpen()
        assertEquals(listOf("a"), ids)
        model.select("a")
        assertEquals("a", ui.selectedId)
        now = now.plusSeconds(7200)
        model.tick()
        assertTrue(ui.noMatches)
        assertNull(ui.selectedId)
        model.clear()
        assertFalse(ui.openOnly)
        model.select("missing")
        assertNull(ui.selectedId)
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    @Test fun reportLoadedAfterTheScreenOpensExpiresBetweenMinutes() = runTest {
        val report = VaccineReport(VaccineStatus.LIMITED, now.minusSeconds(86395), now.plusSeconds(5))
        data = listOf(first.copy(vaccine = report))
        backgroundScope.launch { model.watchTime() }
        testScheduler.runCurrent()
        model.open(null)
        testScheduler.runCurrent()
        assertEquals(report, ui.rows.single().status.report)
        now = now.plusSeconds(5)
        testScheduler.advanceTimeBy(5001)
        assertNull(ui.rows.single().status.report)
        assertEquals(report.reportedAt, ui.rows.single().status.lastReportAt)
    }

    @Test fun staffStatusChangesReachTheListAndOpenSheetTogether() = runTest {
        model.open(null)
        model.openDetails(first.id)
        testScheduler.runCurrent()
        for (stock in VaccineStatus.entries) {
            val report = VaccineReport(stock, now.minusSeconds(20), now.plusSeconds(30))
            data = listOf(first.copy(vaccine = report))
            model.refresh()
            testScheduler.runCurrent()
            assertEquals(report, ui.details?.status?.report)
            assertEquals(ui.details?.status, ui.selectedRow?.status)
        }
    }

    @Test fun openSheetPicksUpStaffChangesAndReleasesItsSelection() = runTest {
        model.open(null)
        model.openDetails(first.id)
        backgroundScope.launch { model.watchReports() }
        testScheduler.runCurrent()
        val report = VaccineReport(VaccineStatus.OUT_OF_STOCK, now, now.plusSeconds(3600))
        data = listOf(first.copy(vaccine = report), data.last())
        testScheduler.advanceTimeBy(60_001)
        assertEquals(report, ui.details?.status?.report)
        assertEquals(report, ui.selectedRow?.status?.report)
        offline = true
        testScheduler.advanceTimeBy(60_001)
        assertNull(ui.details?.status?.report)
        assertTrue(ui.details?.status?.reportUnavailable == true)
        assertEquals(2, ui.rows.size)
        offline = false
        testScheduler.advanceTimeBy(60_001)
        assertEquals(report, ui.details?.status?.report)
        assertFalse(requireNotNull(ui.details).status.reportUnavailable)
        model.closeDetails(first.id)
        model.select("b")
        assertNull(ui.details)
        assertEquals("b", ui.selectedId)
    }

    @Test fun detailsKeepIdentityAfterClosingAndDropWithdrawnClinics() = runTest {
        model.open(null)
        model.toggleOpen()
        model.search("Clinic A")
        model.openDetails(first.id)
        testScheduler.runCurrent()
        assertEquals(first.id, ui.details?.center?.id)

        now = now.plusSeconds(7200)
        model.tick()
        assertTrue(ui.rows.isEmpty())
        assertEquals(false, ui.details?.status?.open)
        assertEquals("Clinic A", ui.query)
        assertTrue(ui.openOnly)

        data = data.drop(1)
        model.refresh()
        testScheduler.runCurrent()
        assertNull(ui.details)
    }

    @Test fun retryRestoresTheSelectedPinUnderTheOpenFilter() = runTest {
        data = listOf(first.copy(point = ClinicPoint(16.04, 120.34)))
        model.open(north)
        testScheduler.runCurrent()
        model.toggleOpen()
        model.showMap(true)
        model.selectPin(first.id)
        offline = true
        model.openDetails(first.id)
        testScheduler.runCurrent()
        assertTrue(ui.pins.isEmpty())
        assertNull(ui.selectedId)

        offline = false
        model.refresh()
        testScheduler.runCurrent()
        model.open(north)
        testScheduler.runCurrent()
        assertTrue(ui.mapMode && ui.openOnly)
        assertEquals(first.id, ui.selectedId)
        assertTrue(ui.rows.single().expanded)
    }

    @Test fun restoredDetailsRecheckContactAndHideStaleInformation() = runTest {
        val report = VaccineReport(VaccineStatus.AVAILABLE, now.minusSeconds(10), now.plusSeconds(30))
        data = listOf(first.copy(phone = "0750000000", eligible = true, vaccine = report))
        model.openDetails(first.id)
        testScheduler.runCurrent()
        assertEquals(first.id, ui.selectedId)
        assertEquals("0750000000", ui.details?.phone)
        assertTrue(ui.details!!.showSummary)

        offline = true
        model.refresh()
        testScheduler.runCurrent()
        assertEquals(first.address, ui.details?.center?.address)
        assertNull(ui.details?.phone)
        assertFalse(ui.details!!.showSummary)
        assertNull(ui.details?.status?.report)
        assertNull(ui.details?.status?.open)

        offline = false
        data = listOf(first.copy(phone = "0750000001"))
        model.refresh()
        testScheduler.runCurrent()
        assertEquals("0750000001", ui.details?.phone)
    }

    @Test fun offlineRetainsAddressesWithoutStatusAndRetryDropsWithdrawnClinics() = runTest {
        offline = true
        model.open(null)
        testScheduler.runCurrent()
        assertTrue(ui.failed)
        assertFalse(ui.stale)
        offline = false
        model.refresh()
        testScheduler.runCurrent()
        assertEquals(true, ui.rows.first().status.open)
        offline = true
        model.refresh()
        testScheduler.runCurrent()
        assertTrue(ui.stale)
        assertEquals("A", ui.rows.first().center.address)
        assertNull(ui.rows.first().status.open)
        data = emptyList()
        offline = false
        model.refresh()
        testScheduler.runCurrent()
        assertFalse(ui.failed || ui.noMatches || ui.stale)
        assertTrue(ui.rows.isEmpty())
    }

    @Test fun publishedSchedulesDoNotConferLiveStatus() = runTest {
        val listing = com.rabicheck.app.data.model.PublicListing(
            "Directory", "https://example.org/", java.time.LocalDate.of(2026, 12, 30), "24/7", null,
        )
        data = listOf(first.copy(listing = listing, verifiedAt = null, point = ClinicPoint(16.04, 120.34)), data.last())
        model.open(null)
        testScheduler.runCurrent()
        model.toggleAllDay()
        assertEquals(listOf("a"), ids)
        assertNull(ui.rows.single().status.open)
        model.showMap(true)
        assertEquals(mapOf(north to 1), ui.mappedTowns)
        model.toggleOpen()
        assertTrue(ui.rows.isEmpty())
        assertFalse(ui.missingTown)
        model.clear()
        model.browseTown(Town("3", "West"))
        assertTrue(ui.missingTown)
        model.findAlternatives()
        assertFalse(ui.filtered)
        assertEquals(LocationStatus.REQUEST, ui.trip.status)
    }

    @Test fun resultBackPreservesFiltersAndMapSelectionCanClose() = runTest {
        data = listOf(first.copy(point = ClinicPoint(16.04, 120.34)))
        model.open(north)
        testScheduler.runCurrent()
        model.search("Cli")
        model.showResult("a")
        model.backFromMap()
        assertFalse(ui.mapMode)
        assertEquals("Cli", ui.query)
        model.overview(true)
        model.showMap(true)
        model.selectPin("a")
        model.backFromMap()
        assertTrue(ui.mapMode)
        assertNull(ui.selectedId)
        assertEquals(north, ui.town)
    }
}
