package com.rabicheck.app.ui.centers

import android.content.Context
import androidx.core.view.isVisible
import com.rabicheck.app.R
import com.rabicheck.app.data.model.RoadStep
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.viewmodel.centers.CameraMode
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.LocationStatus
import kotlin.math.ceil
import kotlin.math.roundToInt

// Keep provider names in their language
internal fun Context.instruction(step: RoadStep): String {
    val action = when {
        step.type == "arrive" -> return getString(R.string.clinic_route_arrive)
        step.type == "depart" -> R.string.clinic_route_depart
        step.type in listOf("roundabout", "rotary", "roundabout turn") -> R.string.clinic_route_circle
        step.modifier == "uturn" -> R.string.clinic_route_uturn
        step.modifier.endsWith("left") -> R.string.clinic_route_left
        step.modifier.endsWith("right") -> R.string.clinic_route_right
        else -> R.string.clinic_route_go
    }
    val label = if (step.name.isBlank()) getString(action)
        else getString(R.string.clinic_route_onto, getString(action), step.name)
    return getString(R.string.clinic_route_maneuver, label,
        getString(R.string.clinic_route_distance, step.meters.roundToInt()))
}

internal fun ViewCenterMapBinding.renderMapState(state: CenterListState) = with(root.context) {
    val row = state.selectedRow
    val center = row?.center
    val trip = state.trip
    val road = trip.road
    val route = trip.destination != null
    val here = state.camera == CameraMode.RECENTER && trip.position != null && !route
    val browsing = !here && center == null && !state.overview
    val empty = state.pins.isEmpty()
    val pending = trip.status in listOf(LocationStatus.REQUEST, LocationStatus.PERMISSION, LocationStatus.FINDING)
    val error = if (!route && trip.status in listOf(LocationStatus.DENIED, LocationStatus.OFF)) null else when (trip.status) {
        LocationStatus.DENIED -> R.string.pin_denied
        LocationStatus.OFF -> R.string.pin_off
        LocationStatus.APPROXIMATE -> R.string.pin_imprecise
        LocationStatus.UNAVAILABLE -> R.string.pin_timeout
        else -> null
    }
    mapDay.isSelected = state.allDay
    mapOpen.isSelected = state.openOnly
    mapAbtc.isSelected = state.type == com.rabicheck.app.data.model.CenterType.ABTC
    mapRhu.isSelected = state.type == com.rabicheck.app.data.model.CenterType.RHU
    mapNearest.isSelected = state.focusUser
    mapTown.isSelected = state.town != null
    val following = state.focusUser && trip.position != null
    if (myLocation.isSelected != following) {
        myLocation.isSelected = following
        myLocation.setImageResource(if (following) R.drawable.ic_location_tracking else R.drawable.ic_rabi_crosshair)
    }
    mapProgress.isVisible = state.loading || pending
    browseControls.isVisible = browsing
    browseBottom.isVisible = center == null && !here && !empty
    mapHeading.isVisible = !browsing
    mapTown.text = state.town?.name ?: getString(R.string.center_all)
    mapQuery.text = state.query
    mapFilter.isSelected = state.filtered
    mapFilter.backgroundTintList = getColorStateList(if (state.filtered) R.color.map_soft else R.color.map_surface)
    mapRecenter.isVisible = !state.overview
    mapRecenter.text = resources.getQuantityString(R.plurals.clinic_map_all, state.pins.size, state.pins.size)
    findArea.setText(if (state.overview) R.string.clinic_map_back else R.string.clinic_map_town)
    mapAll.isVisible = center != null && !route && !here
    mapCaption.isVisible = route || state.overview
    mapCaption.setText(when {
        state.overview -> R.string.location_region
        trip.following -> R.string.clinic_route_following
        else -> R.string.clinic_route_title
    })
    mapHeading.backgroundTintList = getColorStateList(if (trip.following) R.color.map_selected else R.color.map_surface)
    mapHeadingText.setTextColor(getColor(if (trip.following) R.color.map_surface else R.color.map_ink))
    mapCaption.setTextColor(getColor(if (trip.following) R.color.map_surface else R.color.map_brown))
    mapHeadingText.text = when {
        route && trip.following && trip.position != null -> road?.currentStep(trip.position)?.let(::instruction)
            ?: center?.name
        route -> center?.name
        here -> getString(R.string.clinic_map_location)
        state.overview -> getString(R.string.clinic_map_overview)
        else -> getString(R.string.clinic_map_label)
    }
    mapBack.contentDescription = getString(if (route) R.string.clear_route else R.string.clinic_map_back)
    mapPanel.show(center != null || empty || error != null || here, center?.id.takeUnless { here }, trip)
    mapDetailsContainer.isVisible = center != null && !route && !here
    mapDetails.text = center?.let { getString(R.string.center_area, clinicType(it), getString(R.string.clinic_more)) }
    mapsFallback.isVisible = center != null && !here
    mapsFallback.isEnabled = !state.loading
    mapTitle.isVisible = (road == null && (center != null || empty || here)) || trip.following
    mapBody.isVisible = mapTitle.isVisible && !trip.following
    mapStock.isVisible = row != null && !route && !here
    mapInfo.isVisible = mapStock.isVisible && row?.meters != null
    if (mapStock.isVisible && row != null) {
        mapStock.showStock(row.status)
        mapReport.showReport(row.status)
    } else mapReport.isVisible = false
    if (here) {
        mapTitle.setText(R.string.clinic_map_location)
        mapBody.setText(if (trip.status == LocationStatus.APPROXIMATE) R.string.pin_imprecise else R.string.pin_ready)
    } else if (center != null) {
        mapTitle.text = center.name
        mapBody.text = center.address.ifBlank { getString(R.string.address_unknown) }
        mapInfo.text = distanceLabel(row, state.nearestId)
    } else {
        val message = when {
            state.loading -> R.string.center_loading to R.string.map_note
            state.stale -> R.string.center_stale to R.string.center_stale_body
            state.failed -> R.string.center_unavailable to R.string.center_offline_body
            state.noMatches -> R.string.center_no_matches to R.string.center_no_matches_body
            state.rows.isEmpty() -> R.string.center_empty to R.string.center_empty_body
            else -> R.string.map_no_points to R.string.map_no_points_body
        }
        mapTitle.setText(message.first)
        mapBody.setText(message.second)
        if (state.missingTown) {
            mapTitle.text = getString(R.string.clinic_missing_town, state.town?.name)
            mapBody.setText(R.string.clinic_missing_help)
        }
    }
    mapLocationNote.isVisible = error != null && !here && (route || center == null)
    if (error != null) mapLocationNote.setText(error)
    mapLocationSettings.isVisible = error != null && trip.status != LocationStatus.UNAVAILABLE && (route || center == null || here)
    val failed = trip.status == LocationStatus.FAILED || trip.status == LocationStatus.OFFLINE
    routeInfo.textSize = if (failed) 16f else 20f
    routeInfo.isVisible = route && (road != null || failed || trip.status == LocationStatus.ROUTING)
    routeInfo.text = when {
        road != null -> getString(R.string.clinic_route_short, ceil(road.durationSeconds / 60).toInt(), road.distanceMeters / 1000)
        trip.status == LocationStatus.OFFLINE -> getString(R.string.route_offline)
        failed -> getString(R.string.route_failed)
        else -> getString(R.string.route_loading)
    }
    routeCredit.isVisible = road != null
    routeClear.isVisible = route && !trip.following
    pinActions.isVisible = center != null && !here
    mapDirections.isVisible = !route || failed || error != null
    if (failed) mapDirections.showAction(R.string.town_retry, R.drawable.ic_clinic_directions)
    else mapDirections.showDirections(center?.point != null)
    mapDirections.isEnabled = !state.loading
    mapCall.isEnabled = !state.loading
    mapCall.showPhone(center?.phone != null)
    routeFollow.isVisible = road != null
    if (trip.following) {
        routeFollow.setText(R.string.clinic_route_end)
        routeFollow.icon = null
    } else if (road != null) {
        routeFollow.showAction(R.string.clinic_route_follow, R.drawable.ic_rabi_navigation)
    }
    routeSteps.isVisible = road?.steps?.isNotEmpty() == true
    mapMissing.isVisible = empty && state.rows.isNotEmpty() && !state.failed && center == null
    mapClear.isVisible = center == null && state.filtered && empty
    mapClear.setText(if (state.missingTown) R.string.find_nearest else R.string.center_clear)
    mapRefresh.isVisible = !state.loading && (state.failed || empty && center == null)
    mapRefresh.setText(if (state.failed) R.string.town_retry else R.string.posts_refresh)
}
