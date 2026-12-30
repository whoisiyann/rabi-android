package com.rabicheck.app

import android.app.Activity
import android.app.Instrumentation
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.action.GeneralClickAction
import androidx.test.espresso.action.Press
import androidx.test.espresso.action.Tap
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.doubleClick
import androidx.test.espresso.action.ViewActions.closeSoftKeyboard
import androidx.test.espresso.action.ViewActions.pressImeActionButton
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.doesNotExist
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleCallback
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.ClinicPoint
import com.rabicheck.app.data.model.Pangasinan
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.data.model.VaccineReport
import com.rabicheck.app.data.model.VaccineStatus
import com.rabicheck.app.data.repository.CenterRepository
import com.rabicheck.app.data.repository.OnboardingPreferences
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.di.townDirectoryFactory
import com.rabicheck.app.ui.centers.CenterListFragment
import com.rabicheck.app.ui.centers.StreetMap
import com.rabicheck.app.ui.centers.StreetMapSource
import com.rabicheck.app.ui.centers.clinicMapOptions
import com.rabicheck.app.ui.centers.osmStreetMaps
import com.rabicheck.app.ui.towns.TownPickerDialog
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.towns.TownDirectoryViewModel
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.hamcrest.Matchers.allOf
import org.hamcrest.Matchers.not
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView

@RunWith(AndroidJUnit4::class)
class CenterListTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val args = InstrumentationRegistry.getArguments()
    private val now = Instant.parse("2026-12-28T02:00:00Z")
    private val town = Town("a", "North")
    private val clinic = Center("1", "Example Clinic", CenterType.ABTC, town, "Block A", now,
        mapOf(DayOfWeek.MONDAY to listOf(480 until 960)), null)
    private var clinics = listOf(clinic, clinic.copy(id = "2", name = "Example Rural Health Unit",
        type = CenterType.RHU, town = Town("b", "South"), hours = emptyMap()))
    private var serverError = false
    private var disconnected = false

    @Test fun clinicSearchLeavesRoomForDismissalAndTheTownHint() = withHome {
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_query)).perform(click())
        onView(withId(R.id.query)).check { view, _ ->
            val field = view as EditText
            val width = field.width - field.compoundPaddingLeft - field.compoundPaddingRight
            assertTrue("Search hint is clipped", field.paint.measureText(field.hint.toString()) <= width)
        }
        onView(withId(R.id.query)).perform(replaceText("rural"), pressImeActionButton())
        onView(withId(R.id.center_query)).check(matches(withText("rural")))
        onView(withId(R.id.center_query)).perform(click())
        onView(withId(R.id.query)).check(matches(withText("rural")))
        tapOutsideSheet()
        onView(withId(R.id.center_query)).check(matches(withText("rural")))
    }

    // Exposed sheet backdrop
    private fun tapOutsideSheet() {
        val tapOutside = GeneralClickAction(Tap.SINGLE, { sheet ->
            val position = IntArray(2)
            sheet.getLocationOnScreen(position)
            val y = position[1] - 8 * sheet.resources.displayMetrics.density
            floatArrayOf(position[0] + sheet.width / 2f, y)
        }, Press.FINGER, InputDevice.SOURCE_TOUCHSCREEN, MotionEvent.BUTTON_PRIMARY)
        onView(withId(R.id.sheet)).perform(tapOutside)
    }

    @Test fun clinicSearchFiltersByTownAndKeepsQueryAfterRecreation() = withHome { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_query)).perform(click())
        onView(withId(R.id.query)).check(matches(hasFocus())).perform(replaceText("sou"))
        scenario.recreate()
        onView(withId(R.id.query)).check(matches(withText("sou")))
        capture("search-results")
        // Keyboard Back handling
        pressBack()
        var sheetOpen = false
        onView(withId(R.id.sheet)).check { sheet, _ -> sheetOpen = sheet != null }
        if (sheetOpen) pressBack()
        onView(withId(R.id.center_query)).check(matches(withText("sou")))
        onView(withText("Example Rural Health Unit")).check(matches(isDisplayed()))
        onView(withText("Example Clinic")).check(doesNotExist())
    }

    @Test fun clinicSearchClearKeepsFiltersAndClearFiltersKeepsHome() = withHome(town) {
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_rhu)).perform(click())
        onView(withId(R.id.center_query)).perform(click())
        onView(withId(R.id.query)).perform(replaceText("South"))
        onView(withId(R.id.clear)).perform(click())
        onView(withId(R.id.query)).check(matches(withText("")))
        onView(withId(R.id.search_status)).check(matches(withText(R.string.search_no_matches)))
        onView(withId(R.id.show_results)).check(matches(isCompletelyDisplayed()))
        capture("search-none")
        onView(withId(R.id.search_action)).perform(scrollTo(), click())
        onView(withId(R.id.show_results)).perform(click())
        onView(withId(R.id.center_town)).check(matches(withText(R.string.center_all)))
        onView(withId(R.id.center_rhu)).check(matches(not(isSelected())))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
    }

    @Test fun clinicSearchRetriesStaleHoursWithoutClearingOpenNow() = withHome { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_open)).perform(click())
        scenario.onActivity { serverError = true }
        scenario.recreate()
        onView(withId(R.id.center_query)).perform(click())
        onView(withId(R.id.search_status)).check(matches(withText(R.string.center_stale)))
        scenario.onActivity { serverError = false }
        onView(withId(R.id.search_action)).check(matches(withText(R.string.town_retry)))
            .perform(scrollTo(), click())
        onView(withId(R.id.show_results)).perform(click())
        onView(withId(R.id.center_open)).check(matches(isSelected()))
        onView(withText("Example Clinic")).check(matches(isDisplayed()))
    }

    @Test fun clinicSearchShowsServerErrorThenEmptyAfterRetry() {
        serverError = true
        withHome { scenario ->
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withId(R.id.center_query)).perform(click())
            onView(withId(R.id.query)).perform(replaceText("Example"))
            onView(withId(R.id.search_status)).check(matches(withText(R.string.center_unavailable)))
            scenario.onActivity {
                clinics = emptyList()
                serverError = false
            }
            onView(withId(R.id.search_action)).perform(scrollTo(), click())
            onView(withId(R.id.search_status)).check(matches(withText(R.string.center_empty)))
            onView(withId(R.id.close)).perform(scrollTo(), click())
            onView(withId(R.id.center_query)).check(matches(withText("Example")))
        }
    }

    private fun searchClinics(query: String) {
        onView(withId(R.id.center_query)).perform(click())
        onView(withId(R.id.query)).perform(replaceText(query))
        onView(withId(R.id.show_results)).perform(click())
    }

    @Test fun searchAreaOpensFromTownAndBackCancels() = withHome(town) {
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_town)).perform(click())
        onView(withId(R.id.up)).check(matches(isDisplayed()))
        onView(withText(R.string.town_title)).check(matches(isDisplayed()))
        capture("area")
        pressBack()
        onView(withId(R.id.center_town)).check(matches(withText("North")))
    }

    @Test fun areaDraftSurvivesRecreationAndApplyKeepsHomeAndQuery() = withHome(town) { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        searchClinics("Example")
        onView(withId(R.id.center_town)).perform(click())
        onView(withId(R.id.area_picker)).perform(click())
        onView(withId(R.id.open_search)).perform(click())
        onView(withId(R.id.query)).perform(replaceText(" sou"))
        capture("area-search")
        onView(withId(R.id.query)).perform(closeSoftKeyboard())
        onView(withText("South")).perform(click())
        scenario.recreate()
        onView(withId(R.id.area_town)).check(matches(withText("South")))
        areaAction(scenario, R.id.area_apply)
        onView(withId(R.id.center_town)).check(matches(withText("South")))
        onView(withId(R.id.center_query)).check(matches(withText("Example")))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
    }

    // Process death restoration
    private fun restoreSearchArea(scenario: ActivityScenario<MainActivity>) {
        scenario.onActivity { activity ->
            val nav = (activity.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment).navController
            nav.navigate(R.id.centers)
            nav.navigate(R.id.center_area_options)
        }
    }

    @Test fun restoringAreaBeforeCentersKeepsAppliedTown() = withHome(town) { scenario ->
        restoreSearchArea(scenario)
        onView(withId(R.id.area_picker)).perform(click())
        onView(withText("South")).perform(click())
        areaAction(scenario, R.id.area_apply)
        onView(withId(R.id.center_town)).check(matches(withText("South")))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
    }

    @Test fun restoringAreaBeforeCentersKeepsViewAll() = withHome(town) { scenario ->
        restoreSearchArea(scenario)
        areaAction(scenario, R.id.area_all)
        onView(withId(R.id.center_town)).check(matches(withText(R.string.center_all)))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
    }

    @Test fun applyingProvinceFromPickerKeepsQueryAndType() = withHome(Town("a", "San Carlos City")) { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        searchClinics("Example")
        onView(withId(R.id.center_abtc)).perform(click())
        onView(withId(R.id.center_town)).perform(click())
        onView(withId(R.id.area_town)).check(matches(allOf(withText("San Carlos City"), isCompletelyDisplayed())))
        capture("area-long")
        onView(withId(R.id.area_picker)).perform(click())
        onView(withText(R.string.town_all)).perform(click())
        areaAction(scenario, R.id.area_apply)
        onView(withId(R.id.center_town)).check(matches(withText(R.string.center_all)))
        onView(withId(R.id.center_query)).check(matches(withText("Example")))
        onView(withId(R.id.center_abtc)).check(matches(isSelected()))
    }

    @Test fun areaFromMapSupportsCancelAndViewAll() = withHome(town) { scenario ->
        clinics = listOf(clinic.copy(point = ClinicPoint(16.04, 120.34)))
        onView(withId(R.id.centers_tab)).perform(click())
        searchClinics("Example")
        onView(withId(R.id.center_map)).perform(click())
        onView(withContentDescription(clinic.name)).perform(click())
        scenario.onActivity { it.findViewById<RecyclerView>(R.id.center_list).scrollToPosition(0) }
        onView(withId(R.id.center_region)).perform(click())
        onView(withId(R.id.area_picker)).perform(click())
        onView(withText("South")).perform(click())
        onView(withId(R.id.up)).perform(click())
        onView(withId(R.id.center_map)).check(matches(isSelected()))
        onView(withContentDescription(clinic.name)).check(matches(isSelected()))
        onView(withId(R.id.center_region)).perform(click())
        onView(withId(R.id.area_town)).check(matches(withText("North")))
        areaAction(scenario, R.id.area_all)
        onView(withId(R.id.center_map)).check(matches(isSelected()))
        pressBack()
        onView(withId(R.id.center_town)).check(matches(withText(R.string.center_all)))
        onView(withId(R.id.center_query)).check(matches(withText("")))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
    }

    @Test fun offlineTownsAllowProvinceExit() = withHome(town) { scenario ->
        serverError = true
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_region)).perform(click())
        onView(withId(R.id.area_picker)).perform(click())
        onView(withText(R.string.town_unavailable)).check(matches(isDisplayed()))
        pressBack()
        areaAction(scenario, R.id.area_all)
        onView(withId(R.id.center_town)).check(matches(withText(R.string.center_all)))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
    }

    private fun areaAction(scenario: ActivityScenario<MainActivity>, id: Int) {
        scenario.onActivity {
            val scroll = it.findViewById<androidx.core.widget.NestedScrollView>(R.id.area_scroll)
            scroll.scrollTo(0, scroll.getChildAt(0).height)
        }
        onView(withId(id)).perform(click())
    }

    @Test fun locationDeclineStillAllowsManualArea() = withHome { scenario ->
        assumeTrue(instrumentation.targetContext.checkSelfPermission(
            android.Manifest.permission.ACCESS_COARSE_LOCATION,
        ) != PackageManager.PERMISSION_GRANTED)
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_region)).perform(click())
        capture("area-default")
        onView(withId(R.id.area_locate)).perform(click())
        onView(withText(R.string.area_permission)).check(matches(isDisplayed()))
        capture("area-permission")
        onView(withId(R.id.grant)).check(matches(isCompletelyDisplayed()))
        onView(withId(R.id.deny)).check(matches(isCompletelyDisplayed())).perform(click())
        onView(withText(R.string.location_denied)).check(matches(isDisplayed()))
        capture("area-denied")
        onView(withId(R.id.area_picker)).perform(click())
        onView(withText("North")).perform(click())
        areaAction(scenario, R.id.area_apply)
        onView(withId(R.id.center_town)).check(matches(withText("North")))
        assertNull(TownPreferences(instrumentation.targetContext).selected)
    }

    @Test fun disabledDeviceLocationKeepsDraftAndManualPicker() {
        assumeTrue(args.getString("disabledLocation") == "true")
        withHome(town) { scenario ->
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withId(R.id.center_town)).perform(click())
            onView(withId(R.id.area_locate)).perform(click())
            onView(withText(R.string.location_failed)).check(matches(isDisplayed()))
            onView(withId(R.id.area_town)).check(matches(withText("North")))
            capture("area-unavailable")
            onView(withId(R.id.area_picker)).perform(click())
            onView(withText("South")).perform(click())
            areaAction(scenario, R.id.area_apply)
            onView(withId(R.id.center_town)).check(matches(withText("South")))
            assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
        }
    }

    @Test fun streetMapIsKeylessAndDoesNotPrefetch() {
        val context = instrumentation.targetContext
        val info = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        assertNull(info.metaData?.getString("com.google.android.geo.API_KEY"))
        instrumentation.runOnMainSync {
            MapLibre.getInstance(context)
            val options = clinicMapOptions(context)
            assertTrue(options.scrollGesturesEnabled)
            assertTrue(options.zoomGesturesEnabled)
            assertEquals(0, options.prefetchZoomDelta)
        }
    }

    @Test fun liveOsmCreditLeavesSouthernClinicTappableOnShortMaps() {
        assumeTrue(args.getString("liveOsm") == "true")
        withHome { scenario ->
            val south = ClinicPoint(15.630, 120.250)
            assertTrue(Pangasinan.contains(south))
            clinics = listOf(clinic.copy(point = south))
            openStreetMap(scenario, osmStreetMaps)
            scenario.onActivity { activity ->
                val map = activity.findViewById<com.rabicheck.app.ui.centers.CenterMapView>(R.id.clinic_map)
                map.limitHeight = { _, target -> target * 180 / 48 }
                map.requestLayout()
            }
            onView(withId(R.id.osm_credit)).check(matches(isCompletelyDisplayed()))
            scenario.onActivity { activity ->
                val street = android.graphics.Rect()
                val credit = android.graphics.Rect()
                assertTrue(activity.findViewById<View>(R.id.street_map).getGlobalVisibleRect(street))
                assertTrue(activity.findViewById<View>(R.id.osm_credit).getGlobalVisibleRect(credit))
                assertFalse("Credit covers the southern part of the map", android.graphics.Rect.intersects(street, credit))
            }
            capture("south")
            onView(allOf(withContentDescription(clinic.name), isDisplayed())).perform(click())
            onView(withId(R.id.map_body)).check(matches(withText("Block A")))
        }
    }

    @Test fun liveOsmTilesAndSelectionSurviveDisconnect() {
        assumeTrue(args.getString("liveOsm") == "true")
        withHome { scenario ->
            clinics = listOf(clinic.copy(point = ClinicPoint(16.04, 120.34)))
            val network = MutableStateFlow(true)
            openStreetMap(scenario, StreetMapSource({ network }, osmStreetMaps.create))
            onView(allOf(withContentDescription(clinic.name), isDisplayed())).perform(click())
            onView(withId(R.id.map_body)).check(matches(withText("Block A")))
            capture("osm")
            onView(withId(R.id.map_recenter)).perform(click())
            // Camera idle pins
            val pin = allOf(withContentDescription(clinic.name), isDisplayed())
            awaitScreen(scenario, "Pin did not return after recentering") {
                hasDescendant(pin).matches(it.findViewById<View>(R.id.street_map))
            }
            onView(pin).check(matches(isSelected()))
            scenario.onActivity { network.value = false }
            onView(withId(R.id.clinic_map)).check(matches(isDisplayed()))
            onView(isAssignableFrom(MapView::class.java)).check(doesNotExist())
            onView(withContentDescription(clinic.name)).check(matches(allOf(isDisplayed(), isSelected())))
            capture("regional")
            pressBack()
            onView(withId(R.id.center_list_mode)).check(matches(isSelected()))
        }
    }

    @Test fun liveOsmSupportsZoomAndPanWithoutDirectoryRows() {
        assumeTrue(args.getString("liveOsm") == "true")
        withHome { scenario ->
            clinics = emptyList()
            openStreetMap(scenario, osmStreetMaps)
            onView(withId(R.id.map_title)).check(matches(withText(R.string.center_empty)))
            capture("osm-empty")
            lateinit var map: MapLibreMap
            scenario.onActivity { activity ->
                val frame = activity.findViewById<android.view.ViewGroup>(R.id.street_map)
                (frame.getChildAt(0) as MapView).getMapAsync { map = it }
            }
            var initialZoom = 0.0
            scenario.onActivity {
                map.addOnCameraIdleListener {
                    val position = map.cameraPosition
                    // Empty test directory
                    android.util.Log.i("ProvinceTest", "Camera settled at ${position.target}, zoom ${position.zoom}")
                }
                initialZoom = map.cameraPosition.zoom
                assertEquals(initialZoom, map.minZoomLevel, 0.01)
                val visible = map.projection.visibleRegion.latLngBounds
                assertTrue(visible.contains(LatLng(Pangasinan.north, Pangasinan.west)))
                assertTrue(visible.contains(LatLng(Pangasinan.south, Pangasinan.east)))
            }
            onView(withId(R.id.street_map)).perform(doubleClick())
            // Street map readiness
            awaitScreen(scenario, "Double tap did not settle on the street layer") {
                val layer = it.findViewById<android.view.ViewGroup>(R.id.street_map).getChildAt(1)
                layer.isShown && layer.willNotDraw() && map.cameraPosition.zoom > initialZoom + 0.95
            }
            var longitude = 0.0
            scenario.onActivity { longitude = checkNotNull(map.cameraPosition.target).longitude }
            // Timed drag gesture
            val bounds = android.graphics.Rect()
            scenario.onActivity {
                val frame = it.findViewById<View>(R.id.street_map)
                check(frame.hasWindowFocus() && frame.getGlobalVisibleRect(bounds))
            }
            val start = bounds.centerX() + bounds.width() / 5
            val end = bounds.centerX() - bounds.width() / 5
            val y = bounds.centerY()
            val gesture = instrumentation.uiAutomation.executeShellCommand("input swipe $start $y $end $y 470")
            android.os.ParcelFileDescriptor.AutoCloseInputStream(gesture).use { it.readBytes() }
            awaitScreen(scenario, "Eastward pan did not move the camera") {
                val layer = it.findViewById<android.view.ViewGroup>(R.id.street_map).getChildAt(1)
                layer.isShown && checkNotNull(map.cameraPosition.target).longitude > longitude + 0.01
            }
            capture("osm-pan")
            onView(withId(R.id.map_recenter)).perform(click())
            awaitScreen(scenario, "Overview not restored") { kotlin.math.abs(map.cameraPosition.zoom - initialZoom) < 0.01 }
            awaitScreen(scenario, "Regional labels should return at overview zoom") {
                !it.findViewById<android.view.ViewGroup>(R.id.street_map).getChildAt(1).willNotDraw()
            }
            scenario.onActivity {
                val center = checkNotNull(map.cameraPosition.target)
                assertEquals(120.335, center.longitude, 0.01)
                assertEquals(16.03, center.latitude, 0.01)
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(40.0, 20.0), 0.0))
            }
            awaitScreen(scenario, "Could escape the province") {
                val camera = map.cameraPosition
                val center = checkNotNull(camera.target)
                camera.zoom >= initialZoom - 0.01 &&
                    kotlin.math.abs(center.longitude - 120.335) < 0.01 &&
                    kotlin.math.abs(center.latitude - 16.03) < 0.01
            }
            onView(withId(R.id.clinic_map)).check(matches(withEffectiveVisibility(Visibility.INVISIBLE)))
        }
    }

    private fun openStreetMap(scenario: ActivityScenario<MainActivity>, source: StreetMapSource) {
        onView(withId(R.id.centers_tab)).perform(click())
        scenario.onActivity { activity ->
            val host = activity.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment
            val fragment = host.childFragmentManager.primaryNavigationFragment as CenterListFragment
            fragment.streetMaps = source
        }
        onView(withId(R.id.center_map)).perform(click())
        awaitScreen(scenario, "No fully rendered OSM tiles") {
            it.findViewById<View>(R.id.clinic_map).visibility == View.INVISIBLE
        }
        onView(withId(R.id.osm_credit)).check(matches(isCompletelyDisplayed()))
    }

    private fun awaitScreen(
        scenario: ActivityScenario<MainActivity>,
        message: String,
        waitMillis: Long = 15_000,
        ready: (MainActivity) -> Boolean,
    ) {
        val deadline = SystemClock.uptimeMillis() + waitMillis
        while (SystemClock.uptimeMillis() < deadline) {
            var done = false
            scenario.onActivity { done = ready(it) }
            if (done) return
            SystemClock.sleep(100)
        }
        fail(message)
    }

    @Test fun loadedStreetMapAndFallbackShareClinicSelectionAndBack() = withHome { scenario ->
        clinics = listOf(clinic.copy(point = ClinicPoint(16.04, 120.34)))
        onView(withId(R.id.centers_tab)).perform(click())
        val network = MutableStateFlow(true)
        lateinit var loaded: () -> Unit
        var closed = 0
        scenario.onActivity { activity ->
            val host = activity.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment
            val fragment = host.childFragmentManager.primaryNavigationFragment as CenterListFragment
            fragment.streetMaps = StreetMapSource({ network }) { view, state ->
                object : StreetMap {
                    val pin = View(activity).apply {
                        contentDescription = "Street marker"
                        setOnClickListener { view.clinicMap.onChoose(state.value.pins) }
                    }
                    override fun load(onLoaded: () -> Unit, onError: () -> Unit) {
                        loaded = onLoaded
                        view.streetMap.addView(pin)
                    }
                    override fun close() {
                        view.streetMap.removeView(pin)
                        closed++
                    }
                }
            }
        }
        onView(withId(R.id.center_map)).perform(click())
        onView(withId(R.id.clinic_map)).check(matches(isDisplayed()))
        scenario.onActivity { loaded() }
        onView(withId(R.id.clinic_map)).check(matches(withEffectiveVisibility(Visibility.INVISIBLE)))
        scenario.onActivity {
            val list = it.findViewById<RecyclerView>(R.id.center_list)
            val street = it.findViewById<View>(R.id.street_map)
            assertTrue(list.clipToPadding)
            val usableHeight = list.height - list.paddingTop - list.paddingBottom
            assertTrue(street.height <= usableHeight - 48 * street.resources.displayMetrics.density)
        }
        onView(withContentDescription("Street marker")).perform(click())
        onView(withId(R.id.map_body)).check(matches(withText("Block A")))
        scenario.onActivity { network.value = false }
        onView(withContentDescription(clinic.name)).check(matches(allOf(isDisplayed(), isSelected())))
        scenario.onActivity { assertFalse(it.findViewById<RecyclerView>(R.id.center_list).clipToPadding) }
        scenario.onActivity { network.value = true }
        onView(withId(R.id.clinic_map)).check(matches(isDisplayed()))
        scenario.onActivity { loaded() }
        pressBack()
        onView(withId(R.id.center_list_mode)).check(matches(isSelected()))
        assertEquals(2, closed)
    }

    @Test fun tabOpensAndReturnsHome() = withHome {
        val tab = allOf(withParent(withId(R.id.tabs)), hasDescendant(withText(R.string.home_centers)))
        onView(tab).perform(click())
        onView(tab).check(matches(isSelected()))
        capture("list")
        onView(withId(R.id.quick_actions)).perform(click())
        onView(withId(R.id.close_menu)).perform(click())
        onView(tab).check(matches(isSelected()))
        pressBack()
        onView(withId(R.id.home_tab)).check(matches(isSelected()))
    }

    @Test fun filtersSurviveRecreationAndClearLeavesHomeUntouched() = withHome(town) { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_town)).check(matches(withText("North")))
        onView(withId(R.id.center_rhu)).perform(click())
        onView(withId(R.id.state_title)).check(matches(withText(R.string.center_no_matches)))
        onView(withId(R.id.center_rhu)).perform(click())
        searchClinics("CLIN")
        onView(withId(R.id.center_open)).perform(click())
        scenario.recreate()
        onView(withId(R.id.center_query)).check(matches(withText("CLIN")))
        onView(withId(R.id.center_open)).check(matches(isSelected()))
        onView(withText("Example Clinic")).check(matches(isDisplayed()))
        onView(withId(R.id.center_view)).perform(click())
        onView(withId(R.id.up)).check(matches(isDisplayed()))
        onView(withText("Block A")).check(matches(isDisplayed()))
        pressBack()
        awaitScreen(scenario, "Clinic list did not return") {
            it.findViewById<View>(R.id.center_query)?.isShown == true
        }
        onView(withId(R.id.center_query)).check(matches(withText("CLIN")))
        onView(withId(R.id.center_open)).check(matches(isSelected()))
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_rhu)).perform(click())
        onView(withId(R.id.center_clear)).perform(click())
        onView(withId(R.id.center_query)).check(matches(withText("")))
        onView(withId(R.id.center_town)).check(matches(withText(R.string.center_all)))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
        onView(withId(R.id.guide_tab)).perform(click())
        onView(withId(R.id.centers_tab)).perform(click())
        pressBack()
        onView(withId(R.id.guide_tab)).check(matches(isSelected()))
        pressBack()
        onView(withId(R.id.home_tab)).check(matches(isSelected()))
    }

    @Test fun mapOpensInPlaceAndBackRestoresList() = withHome {
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_map)).perform(click())
        onView(withId(R.id.center_map)).check(matches(isSelected()))
        onView(withId(R.id.map_title)).check(matches(withText(R.string.map_no_points)))
        pressBack()
        onView(withId(R.id.center_list_mode)).check(matches(isSelected()))
        pressBack()
        onView(withId(R.id.home_tab)).check(matches(isSelected()))
    }

    @Test fun mapPinSharesSelectionAndQueryAcrossRecreation() = withHome { scenario ->
        clinics = listOf(clinic.copy(point = ClinicPoint(16.04, 120.34)), clinics.last())
        onView(withId(R.id.centers_tab)).perform(click())
        searchClinics("CLIN")
        onView(withId(R.id.center_open)).perform(click())
        onView(withId(R.id.center_map)).perform(click())
        onView(withContentDescription(clinic.name)).check { view, _ ->
            val dp = view.resources.displayMetrics.density
            assertTrue(view.width >= 48 * dp)
            assertTrue(view.width - view.paddingLeft - view.paddingRight <= 25 * dp)
            val icon = view as android.widget.ImageView
            val bounds = android.graphics.RectF(icon.drawable.bounds)
            icon.imageMatrix.mapRect(bounds)
            assertTrue(bounds.width() in 20 * dp..25 * dp)
        }.perform(click())
        onView(withId(R.id.map_title)).check(matches(withText(clinic.name)))
        onView(withId(R.id.map_body)).check(matches(withText("Block A")))
        scenario.recreate()
        onView(withId(R.id.center_map)).check(matches(isSelected()))
        onView(withContentDescription(clinic.name)).check(matches(isSelected()))
        onView(withId(R.id.center_list_mode)).perform(click())
        onView(withId(R.id.center_query)).check(matches(withText("CLIN")))
        onView(withId(R.id.center_open)).check(matches(isSelected()))
        onView(withText("Block A")).check(matches(isDisplayed()))
    }

    @Test fun mapShowsFilteredPinsAndGroupsNearbyClinics() = withHome { scenario ->
        val point = ClinicPoint(16.398, 119.943)
        clinics = listOf(
            clinic.copy(point = point),
            clinics.last().copy(point = point, address = "Block B"),
            clinic.copy(id = "3", name = "Sample C", point = ClinicPoint(16.04, 120.28)),
            clinic.copy(id = "4", name = "Sample D", point = ClinicPoint(16.02, 120.35)),
            clinic.copy(id = "5", name = "Sample E", point = ClinicPoint(16.02, 120.74)),
            clinic.copy(id = "6", name = "Sample F", point = ClinicPoint(15.93, 120.34)),
        )
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_map)).perform(click())
        onView(withId(R.id.map_title)).check(matches(withText(R.string.map_tap)))
        capture("map")
        onView(allOf(withText("2"), withParent(withId(R.id.clinic_map)))).perform(click())
        onView(withText("Example Rural Health Unit")).perform(click())
        onView(withId(R.id.map_body)).check(matches(allOf(withText("Block B"), isCompletelyDisplayed())))
        capture("map-caption")
        assertAboveDock(scenario, R.id.map_body)
        scenario.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.center_list)
            // Compact map overflow
            list.scrollBy(0, list.height * 2)
            serverError = true
        }
        onView(withId(R.id.map_refresh)).check(matches(isCompletelyDisplayed()))
        assertAboveDock(scenario, R.id.map_refresh)
        capture("map-selected")
        onView(withId(R.id.map_refresh)).perform(click())
        onView(withId(R.id.map_title)).check(matches(withText(R.string.center_stale)))
        scenario.onActivity { activity ->
            assertEquals(0, activity.findViewById<android.view.ViewGroup>(R.id.clinic_map).childCount)
        }
        pressBack()
        onView(withId(R.id.center_list_mode)).check(matches(isSelected()))
    }

    @Test fun sameNameClinicsShowDistinctAddressesInThePinChooser() = withHome {
        val same = clinic.copy(point = ClinicPoint(16.04, 120.34))
        clinics = listOf(same, same.copy(id = "2", address = "Block B"))
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_map)).perform(click())
        for (address in listOf("Block B", "Block A")) {
            onView(allOf(withText("2"), withParent(withId(R.id.clinic_map)))).perform(click())
            onView(withText(org.hamcrest.Matchers.containsString(address))).perform(click())
            onView(withId(R.id.map_body)).check(matches(withText(address)))
        }
    }

    private fun assertAboveDock(scenario: ActivityScenario<MainActivity>, id: Int) {
        scenario.onActivity { activity ->
            val control = activity.findViewById<android.view.View>(id)
            val dock = activity.findViewById<android.view.View>(R.id.tabs)
            val position = IntArray(2)
            control.getLocationOnScreen(position)
            val bottom = position[1] + control.height
            dock.getLocationOnScreen(position)
            assertTrue(bottom <= position[1])
        }
    }

    @Test fun noMatchesCanBeClearedOnMapAndMissingPointsStayInList() = withHome { scenario ->
        clinics = listOf(clinic.copy(point = ClinicPoint(16.04, 120.34)), clinics.last())
        onView(withId(R.id.centers_tab)).perform(click())
        searchClinics("No match")
        onView(withId(R.id.center_map)).perform(click())
        onView(withId(R.id.map_title)).check(matches(withText(R.string.center_no_matches)))
        assertAboveDock(scenario, R.id.map_clear)
        onView(withId(R.id.map_clear)).perform(click())
        onView(withContentDescription(clinic.name)).check(matches(isDisplayed()))
        onView(withId(R.id.map_missing)).check(matches(isDisplayed()))
        onView(withId(R.id.center_list_mode)).perform(click())
        onView(withText("Example Rural Health Unit")).check(matches(isDisplayed()))
    }

    @Test fun offlineCentersOfferFirstAidAndRetry() {
        disconnected = true
        withHome { scenario ->
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withText(R.string.center_offline_title)).check(matches(isDisplayed()))
            onView(withId(R.id.center_query)).check(doesNotExist())
            capture("offline")
            onView(withId(R.id.center_info)).perform(click())
            onView(withId(R.id.close)).perform(click())
            onView(withId(R.id.offline_aid)).perform(scrollTo(), click())
            onView(withText(R.string.aid_heading)).check(matches(isDisplayed()))
            pressBack()
            onView(withId(R.id.offline_retry)).perform(scrollTo(), click())
            onView(withText(R.string.center_offline_title)).check(matches(isDisplayed()))
            scenario.onActivity { disconnected = false }
            onView(withId(R.id.offline_retry)).perform(scrollTo(), click())
            onView(withId(R.id.center_query)).check(matches(isDisplayed()))
            onView(withText(R.string.center_offline_title)).check(doesNotExist())
        }
    }

    @Test fun directoryOptionsOpenSearchAreaAndReturnToCenters() = withHome(town) {
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_info)).perform(click())
        onView(withId(R.id.close)).check(matches(isDisplayed()))
        capture("about")
        onView(withText(R.string.center_maps)).perform(scrollTo(), click())
        onView(withText("North")).check(matches(isDisplayed()))
        capture("services")
        pressBack()
        onView(withId(R.id.center_town)).check(matches(withText("North")))
        onView(withId(R.id.center_info)).perform(click())
        onView(withId(R.id.location_option)).perform(scrollTo(), click())
        onView(withText(R.string.town_title)).check(matches(isDisplayed()))
        pressBack()
        onView(withId(R.id.center_town)).check(matches(withText("North")))
        assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
    }

    @Test fun retryFromServerErrorReachesEmptyAndMapCanBeCancelled() {
        serverError = true
        withHome { scenario ->
            onView(withId(R.id.guide_tab)).perform(click())
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withId(R.id.state_title)).check(matches(withText(R.string.center_unavailable)))
            capture("unavailable")
            onView(withId(R.id.center_map)).perform(click())
            onView(withId(R.id.map_title)).check(matches(withText(R.string.center_unavailable)))
            pressBack()
            scenario.onActivity {
                clinics = emptyList()
                serverError = false
            }
            onView(withId(R.id.center_retry)).perform(click())
            onView(withId(R.id.state_title)).check(matches(withText(R.string.center_empty)))
            capture("empty")
            onView(withId(R.id.center_map)).perform(click())
            onView(withId(R.id.map_title)).check(matches(withText(R.string.center_empty)))
            capture("map-empty")
            onView(withId(R.id.map_search)).perform(click())
            onView(withText(R.string.center_map_info)).check(matches(isDisplayed()))
            pressBack()
            onView(withId(R.id.center_list_mode)).perform(click())
            onView(withId(R.id.center_info)).perform(click())
            onView(withText(R.string.center_info_body)).check(matches(isDisplayed()))
            onView(withId(R.id.maps_option)).check(matches(hasDescendant(withText(R.string.center_maps_province))))
            pressBack()
            pressBack()
            onView(withId(R.id.guide_tab)).check(matches(isSelected()))
        }
    }

    private fun clinicReport(status: VaccineStatus) =
        VaccineReport(status, now.minusSeconds(3600), now.plusSeconds(3600))

    private fun openClinic(scenario: ActivityScenario<MainActivity>, center: Center) {
        scenario.onActivity { clinics = listOf(center) }
        onView(withId(R.id.centers_tab)).perform(click())
        scenario.onActivity { activity ->
            activity.findViewById<RecyclerView>(R.id.center_list).scrollToPosition(2)
        }
        onView(withId(R.id.center_view)).perform(click())
        onView(withId(R.id.detail_name)).check(matches(withText(center.name)))
    }

    // Check the selected destination
    private fun checkDirections(center: Center, screenshot: String) {
        onView(withText(R.string.detail_directions_heading)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(center.name)).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText("${center.town.name}, Pangasinan")).inRoot(isDialog()).check(matches(isDisplayed()))
        onView(withText(R.string.detail_open_maps)).check(matches(isCompletelyDisplayed()))
        onView(withId(R.id.cancel)).check(matches(isCompletelyDisplayed()))
        capture("directions-$screenshot")
    }

    @Test fun unmappedClinicIncludesTheAddressAfterConfirmation() = withHome { scenario ->
        interceptLinks { links ->
            val center = clinic.copy(vaccine = clinicReport(VaccineStatus.LIMITED))
            openClinic(scenario, center)
            onView(withId(R.id.detail_supply)).check(matches(withText(R.string.detail_limited)))
            capture("limited")
            onView(withId(R.id.schedule)).check { view, _ ->
                assertEquals(3, (view as android.view.ViewGroup).childCount)
            }
            onView(withId(R.id.detail_primary)).perform(click())
            checkDirections(center, "limited")
            onView(withId(R.id.cancel)).perform(click())
            assertTrue(links.isEmpty())
            onView(withId(R.id.detail_primary)).perform(click())
            onView(withId(R.id.action_confirm)).perform(click())
            assertEquals(listOf(
                "https://www.google.com/maps/search/?api=1&query=Example+Clinic+Block+A+North+Pangasinan+Philippines",
            ), links)
            onView(withId(R.id.up)).perform(click())
            onView(withId(R.id.centers_tab)).check(matches(isSelected()))
        }
    }

    @Test fun directionsUseTheUpdatedClinicAfterRecreation() = withHome { scenario ->
        interceptLinks { links ->
            openClinic(scenario, clinic)
            onView(withId(R.id.detail_primary)).perform(click())
            scenario.recreate()
            onView(withText("North, Pangasinan")).inRoot(isDialog()).check(matches(isDisplayed()))

            // Check the updated destination
            scenario.moveToState(Lifecycle.State.CREATED)
            val updated = clinic.copy(name = "A & B #3", town = Town("b", "South"))
            clinics = listOf(updated)
            scenario.moveToState(Lifecycle.State.RESUMED)
            onView(withText("South, Pangasinan")).inRoot(isDialog()).check(matches(isDisplayed()))
            onView(withText(updated.name)).inRoot(isDialog()).check(matches(isDisplayed()))
            assertTrue(links.isEmpty())
            onView(withId(R.id.action_confirm)).perform(click())
            assertEquals(listOf(
                "https://www.google.com/maps/search/?api=1&query=A+%26+B+%233+Block+A+South+Pangasinan+Philippines",
            ), links)
        }
    }

    @Test fun directionsCloseWhenTheDirectoryGoesOffline() = withHome { scenario ->
        interceptLinks { links ->
            openClinic(scenario, clinic)
            onView(withId(R.id.detail_primary)).perform(click())
            onView(withText(R.string.detail_open_maps)).check(matches(isDisplayed()))
            scenario.moveToState(Lifecycle.State.CREATED)
            disconnected = true
            scenario.moveToState(Lifecycle.State.RESUMED)
            awaitScreen(scenario, "Stale clinic still offers directions") {
                it.findViewById<View>(R.id.detail_primary)?.hasWindowFocus() == true
            }
            onView(withId(R.id.action_confirm)).check(doesNotExist())
            onView(withId(R.id.detail_primary)).check(matches(withText(R.string.town_retry)))
            assertTrue(links.isEmpty())
        }
    }

    @Test fun longDirectionsCanBeCancelledOrWithdrawn() = withHome { scenario ->
        val center = clinic.copy(name = "Example Community Hospital and Animal Bite Treatment Center")
        interceptLinks { links ->
            openClinic(scenario, center)
            onView(withId(R.id.detail_primary)).perform(click())
            onView(withText(R.string.pin_missing)).perform(scrollTo()).check(matches(isDisplayed()))
            onView(withId(R.id.action_confirm)).check(matches(isCompletelyDisplayed()))
            onView(withId(R.id.cancel)).check(matches(isCompletelyDisplayed()))
            capture("directions-long")
            tapOutsideSheet()
            onView(withId(R.id.detail_primary)).perform(click())

            // Prevent directions after clinic removal
            scenario.moveToState(Lifecycle.State.CREATED)
            clinics = emptyList()
            scenario.moveToState(Lifecycle.State.RESUMED)
            awaitScreen(scenario, "Withdrawn clinic still offers directions") {
                it.findViewById<View>(R.id.detail_message)?.isShown == true && it.hasWindowFocus()
            }
            onView(withId(R.id.action_confirm)).check(doesNotExist())
            onView(withText(R.string.detail_removed)).check(matches(isDisplayed()))
            assertTrue(links.isEmpty())
        }
    }

    @Test fun allDayScheduleHasAnExplicitDuration() = withHome { scenario ->
        val hours = mapOf(DayOfWeek.MONDAY to listOf(0 until 1440))
        openClinic(scenario, clinic.copy(hours = hours))
        onView(withText(R.string.detail_all_day)).perform(scrollTo()).check(matches(isDisplayed()))
    }

    @Test fun unknownSupplyReportStillShowsItsTimestamp() = withHome { scenario ->
        openClinic(scenario, clinic.copy(vaccine = clinicReport(VaccineStatus.UNKNOWN)))
        onView(withId(R.id.detail_supply)).check(matches(withText(R.string.center_vaccine_unknown)))
        onView(withId(R.id.report)).perform(scrollTo()).check(matches(isDisplayed()))
    }

    @Test fun availableClinicConfirmsPhoneAfterRecreation() = withHome { scenario ->
        val center = clinic.copy(
            phone = "(075) 000-0000", eligible = true,
            hours = DayOfWeek.values().take(5).associateWith { listOf(480 until 1020) },
            vaccine = clinicReport(VaccineStatus.AVAILABLE),
        )
        interceptLinks { links ->
            openClinic(scenario, center)
            capture("available")
            onView(withId(R.id.detail_primary)).perform(click())
            checkDirections(center, "available")
            onView(withId(R.id.close)).perform(click())
            onView(withText(R.string.detail_weekdays)).perform(scrollTo())
            onView(withId(R.id.prepare_summary)).perform(scrollTo(), click())
            onView(withText(R.string.detail_summary_help)).check(matches(isDisplayed()))
            pressBack()
            onView(withId(R.id.detail_phone)).perform(scrollTo(), click())
            scenario.recreate()
            onView(withId(R.id.action_value)).check(matches(withText(center.phone!!)))
            assertTrue(links.isEmpty())
            onView(withId(R.id.action_confirm)).perform(click())
            assertEquals(listOf("tel:0750000000"), links)
        }
    }

    @Test fun closedClinicOffersOtherCentersAndContactFallback() = withHome { scenario ->
        val center = clinic.copy(hours = mapOf(DayOfWeek.MONDAY to emptyList()))
        openClinic(scenario, center)
        onView(withId(R.id.detail_primary)).check(matches(withText(R.string.detail_other)))
        capture("closed")
        onView(withId(R.id.detail_directions)).check { view, _ ->
            val config = view.resources.configuration
            if (config.screenWidthDp >= 320 && config.fontScale <= 1.5f) {
                assertEquals(1, (view as TextView).lineCount)
            }
        }
        interceptLinks { links ->
            onView(withId(R.id.detail_directions)).perform(click())
            checkDirections(center, "closed")
            pressBack()
            assertTrue(links.isEmpty())
        }
        onView(withId(R.id.detail_contact)).perform(click())
        onView(withId(R.id.action_value)).check(matches(withText(R.string.detail_no_phone)))
        capture("contact")
        onView(withId(R.id.action_confirm)).perform(click())
        onView(withId(R.id.detail_primary)).perform(click())
        onView(withId(R.id.center_map)).check(matches(isSelected()))
    }

    @Test fun noStockShowsAlternativesAndHandlesMissingDialer() = withHome { scenario ->
        val center = clinic.copy(phone = "0750000000", vaccine = clinicReport(VaccineStatus.OUT_OF_STOCK))
        interceptLinks(noHandler = true) {
            openClinic(scenario, center)
            onView(withId(R.id.detail_primary)).check(matches(withText(R.string.detail_find_another)))
            capture("no-stock")
            onView(withId(R.id.detail_contact)).perform(click())
            onView(withId(R.id.action_confirm)).perform(click())
            onView(withText(R.string.detail_no_dialer)).check(matches(isDisplayed()))
            scenario.moveToState(Lifecycle.State.CREATED)
            clinics = listOf(center.copy(phone = null))
            scenario.moveToState(Lifecycle.State.RESUMED)
            onView(withId(R.id.action_value)).inRoot(isDialog())
                .check(matches(withText(R.string.detail_no_phone)))
            onView(withId(R.id.action_error)).check(matches(not(isDisplayed())))
            onView(withId(R.id.action_confirm)).perform(click())
            onView(withId(R.id.detail_name)).check(matches(withText(center.name)))
        }
    }

    @Test fun noStockDirectionsStayOpenWhenMapsIsMissing() = withHome { scenario ->
        val center = clinic.copy(vaccine = clinicReport(VaccineStatus.OUT_OF_STOCK))
        interceptLinks(noHandler = true) {
            openClinic(scenario, center)
            onView(withId(R.id.detail_directions)).perform(click())
            checkDirections(center, "no-stock")
            onView(withId(R.id.action_confirm)).perform(click())
            onView(withText(R.string.aid_no_handler)).check(matches(isDisplayed()))
            capture("directions-error")
            onView(withId(R.id.cancel)).perform(click())
            onView(withId(R.id.detail_name)).check(matches(withText(center.name)))
        }
    }

    @Test fun ruralClinicReturnsToSelectedPin() = withHome { scenario ->
        val rural = clinic.copy(type = CenterType.RHU, name = "Example RHU", point = ClinicPoint(16.04, 120.34))
        openClinic(scenario, rural)
        onView(withId(R.id.detail_supply)).check(matches(withText(R.string.center_rhu)))
        capture("rhu")
        onView(withId(R.id.detail_map)).perform(click())
        onView(withId(R.id.center_map)).check(matches(isSelected()))
        onView(withId(R.id.map_title)).check(matches(withText(rural.name)))
        scenario.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.center_list)
            list.scrollBy(0, list.height * 2)
        }
        onView(withId(R.id.map_details)).perform(click())
        onView(withId(R.id.detail_name)).check(matches(withText(rural.name)))
        interceptLinks { links ->
            onView(withId(R.id.detail_primary)).perform(click())
            checkDirections(rural, "rhu")
            onView(withId(R.id.cancel)).perform(click())
            assertTrue(links.isEmpty())
        }
        pressBack()
        awaitScreen(scenario, "Clinic map did not return") {
            it.findViewById<View>(R.id.map_title)?.isShown == true
        }
        onView(withId(R.id.map_title)).check(matches(withText(rural.name)))
    }

    @Test fun contactCannotDialAfterWithdrawal() = withHome { scenario ->
        interceptLinks { links ->
            openClinic(scenario, clinic.copy(phone = "0750000000"))
            onView(withId(R.id.detail_phone)).perform(scrollTo(), click())
            scenario.moveToState(Lifecycle.State.CREATED)
            clinics = emptyList()
            scenario.moveToState(Lifecycle.State.RESUMED)
            awaitScreen(scenario, "Withdrawn clinic still has contact actions") {
                it.findViewById<View>(R.id.detail_message)?.isShown == true && it.hasWindowFocus()
            }
            onView(withText(R.string.detail_removed)).check(matches(isDisplayed()))
            onView(withId(R.id.action_confirm)).check(doesNotExist())
            assertTrue(links.isEmpty())
        }
    }

    private fun interceptLinks(noHandler: Boolean = false, check: (List<String>) -> Unit) {
        val links = mutableListOf<String>()
        val browser = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action != Intent.ACTION_VIEW && intent.action != Intent.ACTION_DIAL) return null
                if (noHandler) throw ActivityNotFoundException()
                links.add(intent.dataString.orEmpty())
                return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
            }
        }
        instrumentation.addMonitor(browser)
        try {
            check(links)
        } finally {
            instrumentation.removeMonitor(browser)
        }
    }

    @Test fun mapsWaitsForConfirmationEvenFromTheFooter() = withHome { scenario ->
        interceptLinks { links ->
            onView(withId(R.id.centers_tab)).perform(click())
            scenario.onActivity {
                val list = it.findViewById<RecyclerView>(R.id.center_list)
                list.scrollToPosition(list.adapter!!.itemCount - 1)
            }
            onView(withId(R.id.center_maps)).perform(click())
            assertTrue(links.isEmpty())
            onView(withId(R.id.abtc_option)).perform(scrollTo(), click())
            assertEquals(listOf(
                "https://www.google.com/maps/search/?api=1&query=Animal+Bite+Treatment+Center+Pangasinan+Philippines",
            ), links)
        }
    }

    @Test fun mapsUsesAppliedAreaAndPreservesHomeTown() = withHome(town) { scenario ->
        interceptLinks { links ->
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withId(R.id.center_info)).perform(click())
            onView(withId(R.id.location_option)).perform(scrollTo(), click())
            onView(withId(R.id.area_picker)).perform(click())
            onView(withText("South")).perform(click())
            areaAction(scenario, R.id.area_apply)

            onView(withId(R.id.center_info)).perform(click())
            onView(withId(R.id.maps_option)).perform(scrollTo(), click())
            onView(withText("South")).check(matches(isDisplayed()))
            onView(withId(R.id.abtc_option)).perform(scrollTo(), click())
            assertEquals(listOf(
                "https://www.google.com/maps/search/?api=1&query=Animal+Bite+Treatment+Center+South+Pangasinan+Philippines",
            ), links)
            assertEquals(town, TownPreferences(instrumentation.targetContext).selected)
        }
    }

    @Test fun mapsOnlySharesChosenServiceAndAreaAfterRecreation() = withHome(Town("a", "North & East")) { scenario ->
        interceptLinks { links ->
            onView(withId(R.id.centers_tab)).perform(click())
            searchClinics("private query")
            onView(withId(R.id.center_info)).perform(click())
            tapOutsideSheet()
            onView(withId(R.id.center_info)).perform(click())
            onView(withId(R.id.maps_option)).perform(scrollTo(), click())
            onView(withId(R.id.cancel)).perform(click())
            onView(withId(R.id.center_info)).perform(click())
            onView(withId(R.id.maps_option)).perform(scrollTo(), click())
            scenario.recreate()
            onView(withText("North & East")).check(matches(isDisplayed()))
            assertTrue(links.isEmpty())
            onView(withId(R.id.rhu_option)).perform(scrollTo(), click())
            assertEquals(listOf(
                "https://www.google.com/maps/search/?api=1&query=Rural+Health+Unit+North+%26+East+Pangasinan+Philippines",
            ), links)
            onView(withId(R.id.center_query)).check(matches(withText("private query")))
        }
    }

    @Test fun missingBrowserKeepsServiceOptionsAvailable() = withHome {
        interceptLinks(noHandler = true) {
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withId(R.id.center_map)).perform(click())
            onView(withId(R.id.map_search)).perform(click())
            onView(withId(R.id.rhu_option)).perform(scrollTo(), click())
            onView(withText(R.string.aid_no_handler)).check(matches(isDisplayed()))
            onView(withId(R.id.cancel)).perform(click())
            onView(withId(R.id.center_map)).check(matches(isSelected()))
        }
    }

    @Test fun clinicTypeAbbreviationsStayOnOneLine() = withHome { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        scenario.onActivity { activity ->
            for (id in listOf(R.id.center_abtc, R.id.center_rhu)) {
                val label = activity.findViewById<android.widget.TextView>(id)
                assertEquals(1, label.lineCount)
                assertEquals(0, label.layout.getEllipsisCount(0))
            }
        }
    }

    @Test fun staleWarningAndMapConfirmationAtTheEndOfTheList() = withHome { scenario ->
        clinics = (1..12).map { clinic.copy(id = it.toString()) }
        onView(withId(R.id.centers_tab)).perform(click())
        scenario.onActivity {
            val list = it.findViewById<RecyclerView>(R.id.center_list)
            list.scrollToPosition(list.adapter!!.itemCount - 1)
            disconnected = true
        }
        onView(withId(R.id.center_retry)).perform(click())
        onView(withId(R.id.state_body)).check(matches(allOf(isDisplayed(), withText(R.string.center_stale_body))))
        onView(withId(R.id.center_maps)).perform(click())
        onView(withText(R.string.center_map_info)).check(matches(isDisplayed()))
        pressBack()
        onView(withId(R.id.centers_tab)).check(matches(isSelected()))
    }

    @Test fun lastActionClearsNavigation() = withHome { scenario ->
        onView(withId(R.id.centers_tab)).perform(click())
        capture("top")
        scenario.onActivity {
            val list = it.findViewById<RecyclerView>(R.id.center_list)
            list.scrollToPosition(list.adapter!!.itemCount - 1)
        }
        onView(withId(R.id.center_clear)).check(matches(isCompletelyDisplayed()))
        scenario.onActivity {
            val clear = it.findViewById<android.view.View>(R.id.center_clear)
            val nav = it.findViewById<android.view.View>(R.id.tabs)
            val point = IntArray(2)
            clear.getLocationOnScreen(point)
            val bottom = point[1] + clear.height
            nav.getLocationOnScreen(point)
            assertTrue(bottom <= point[1])
        }
        capture("bottom")
    }

    // Bring the full card into view
    private fun reveal(scenario: ActivityScenario<MainActivity>, id: Int) {
        scenario.onActivity { activity ->
            val list = activity.findViewById<RecyclerView>(R.id.center_list)
            val target = activity.findViewById<View>(id)
            val bounds = android.graphics.Rect()
            target.getDrawingRect(bounds)
            list.offsetDescendantRectToMyCoords(target, bounds)
            list.scrollBy(0, bounds.bottom - list.height + list.paddingBottom + 24)
        }
    }

    private fun findPin(scenario: ActivityScenario<MainActivity>) {
        clinics = listOf(clinic.copy(point = ClinicPoint(16.05, 120.36), address = "Barangay Bonuan"))
        onView(withId(R.id.centers_tab)).perform(click())
        onView(withId(R.id.center_map)).perform(click())
        onView(withId(R.id.center_query)).perform(click())
        onView(withId(R.id.query)).perform(replaceText("bonuan"), closeSoftKeyboard())
        onView(withText("Example Clinic · North")).inRoot(isDialog()).perform(scrollTo(), click())
        awaitScreen(scenario, "Missing selected pin") {
            it.findViewById<TextView>(R.id.map_body)?.text == "Barangay Bonuan"
        }
        onView(withId(R.id.map_directions)).check(matches(isDisplayed()))
    }

    @Test fun addressSearchSharesOnlyThePin() = withHome { scenario ->
        findPin(scenario)
        interceptLinks { links ->
            onView(withId(R.id.map_directions)).perform(click())
            onView(withId(R.id.route_notice)).perform(scrollTo()).check(matches(isDisplayed()))
            capture("share-notice")
            assertTrue(links.isEmpty())
            onView(withId(R.id.action_confirm)).perform(click())
            assertEquals(listOf(
                "https://www.google.com/maps/dir/?api=1&destination=16.05%2C120.36&travelmode=driving",
            ), links)
        }
    }

    @Test fun mockLocationRouteAndClear() {
        assumeTrue(args.containsKey("mockLocation"))
        val mode = args.getString("mockLocation")
        assumeTrue(android.os.Build.MODEL.contains("sdk", ignoreCase = true))
        withHome { scenario ->
            findPin(scenario)
            if (mode == "offline") {
                scenario.onActivity { disconnected = true }
            }
            onView(withId(R.id.map_directions)).perform(click())
            onView(withId(R.id.route_confirm)).perform(click())
            val target = when (mode) {
                "approximate" -> R.string.pin_imprecise
                "denied" -> R.string.pin_denied
                "off" -> R.string.pin_off
                "offline" -> R.string.route_offline
                else -> null
            }
            if (target != null) {
                awaitScreen(scenario, "No location recovery action") { activity ->
                    val id = if (mode == "offline") R.id.route_info else R.id.location_note
                    activity.findViewById<TextView>(id)?.text == activity.getString(target)
                }
                val action = if (mode == "offline") R.id.maps_fallback else R.id.location_settings
                onView(withId(action)).check(matches(isDisplayed()))
            } else {
                awaitScreen(scenario, "No road from mock location", 45_000) {
                    it.findViewById<View>(R.id.route_credit)?.isShown == true
                }
                onView(withId(R.id.route_clear)).check(matches(isDisplayed()))
                onView(withId(R.id.route_info)).check(matches(isDisplayed()))
                onView(withId(R.id.map_info)).check(matches(withSubstring("km")))
            }
            capture("location-$mode")
            reveal(scenario, R.id.route_clear)
            onView(withId(R.id.route_clear)).perform(click())
            onView(withId(R.id.route_credit)).check(matches(not(isDisplayed())))
            onView(withId(R.id.route_clear)).check(matches(not(isDisplayed())))
        }
    }

    @Test fun hostedCentersShowSourcesAndPins() {
        assumeTrue(args.getString("liveSupabase") == "true")
        clinics = runBlocking { CenterRepository().load() }
        val listed = clinics.filter { it.listing != null }
        args.getString("expectedCount")?.let { assertEquals(it.toInt(), listed.size) }
        args.getString("expectedPins")?.let { count ->
            assertEquals(count.toInt(), listed.count { it.point != null })
        }
        assertTrue(listed.all { it.verifiedAt == null && it.vaccine == null && !it.eligible })
        val mapped = listed.first { it.point != null && it.address.isNotBlank() }
        withHome { scenario ->
            onView(withId(R.id.centers_tab)).perform(click())
            onView(withText(clinics.first().name)).check(matches(isDisplayed()))
            capture("hosted")
            onView(withId(R.id.center_query)).perform(click())
            onView(withId(R.id.query)).perform(replaceText(mapped.address), closeSoftKeyboard())
            val label = "${mapped.name} · ${mapped.town.name}"
            onView(withText(label)).inRoot(isDialog()).perform(scrollTo(), click())
            awaitScreen(scenario, "Missing clinic address") {
                it.findViewById<TextView>(R.id.map_body)?.text == mapped.address
            }
            val source = requireNotNull(mapped.listing).sourceName
            onView(withId(R.id.map_info)).check(matches(withSubstring(source)))
            onView(withId(R.id.map_directions)).check(matches(isDisplayed()))
            capture("hosted-pin")
        }
    }

    @Test fun publicDirectory() {
        assumeTrue(args.getString("liveSupabase") == "true")
        runBlocking {
            val results = CenterRepository().load()
            assertEquals(results.size, results.distinctBy { it.id }.size)
            instrumentation.sendStatus(0, android.os.Bundle().apply {
                putString("stream", "Directory rows ${results.size} and pins ${results.count { it.point != null }}")
            })
        }
    }

    private fun withHome(saved: Town? = null, check: (ActivityScenario<MainActivity>) -> Unit) {
        val context = instrumentation.targetContext
        val preferences = OnboardingPreferences(context)
        val towns = TownPreferences(context)
        val completed = preferences.completed
        val previous = towns.selected
        preferences.completed = false
        towns.selected = saved
        // Offline test dependencies
        val monitor = ActivityLifecycleMonitorRegistry.getInstance()
        val callback = ActivityLifecycleCallback { activity, stage ->
            if (activity is MainActivity && stage == Stage.PRE_ON_CREATE) {
                activity.supportFragmentManager.registerFragmentLifecycleCallbacks(
                    object : FragmentManager.FragmentLifecycleCallbacks() {
                        override fun onFragmentCreated(fm: FragmentManager, f: Fragment, savedInstanceState: android.os.Bundle?) {
                            if (f is TownPickerDialog) {
                                val factory = townDirectoryFactory {
                                    if (serverError || disconnected) throw IOException()
                                    listOf(town, Town("b", "South"))
                                }
                                ViewModelProvider(f, factory)[TownDirectoryViewModel::class.java]
                            }
                        }

                        override fun onFragmentPreAttached(fm: FragmentManager, f: Fragment, context: android.content.Context) {
                            if (f is CenterListFragment) {
                                f.isOffline = { disconnected }
                                if (args.getString("mockLocation") == "road") {
                                    f.streetMaps = osmStreetMaps
                                } else {
                                    f.streetMaps = StreetMapSource({ MutableStateFlow(false) }) { _, _ -> error("Offline") }
                                }
                            }
                        }
                    }, true,
                )
            }
        }
        monitor.addLifecycleCallback(callback)
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val nav = (activity.supportFragmentManager.findFragmentById(R.id.main) as NavHostFragment).navController
                    val factory = viewModelFactory { initializer {
                        CenterListViewModel({ if (serverError || disconnected) throw IOException() else clinics }, { now })
                    } }
                    ViewModelProvider(nav.getViewModelStoreOwner(R.id.onboarding), factory)[CenterListViewModel::class.java]
                    nav.navigate(R.id.home, null, navOptions { popUpTo(R.id.intro) { inclusive = true } })
                }
                check(scenario)
            }
        } finally {
            monitor.removeLifecycleCallback(callback)
            preferences.completed = completed
            towns.selected = previous
        }
    }

    private fun capture(name: String) {
        if (args.getString("captureCenters") != "true") return
        SystemClock.sleep(400)
        val screenshot = instrumentation.uiAutomation.takeScreenshot()
        instrumentation.targetContext.cacheDir.resolve("centers-$name.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        screenshot.recycle()
    }
}
