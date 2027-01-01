package com.rabicheck.app.ui.centers

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.View
import androidx.activity.addCallback
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.getSystemService
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import android.view.ViewGroup.MarginLayoutParams
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navGraphViewModels
import androidx.recyclerview.widget.ConcatAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.R
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.databinding.FragmentCenterListBinding
import com.rabicheck.app.databinding.ViewCenterHeaderBinding
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.databinding.ViewCenterOfflineBinding
import com.rabicheck.app.databinding.ViewCenterStateBinding
import com.rabicheck.app.databinding.ViewCenterTitleBinding
import com.rabicheck.app.ui.home.bindHomeNavigation
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.centers.LocationStatus
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

class CenterListFragment : Fragment(R.layout.fragment_center_list) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)
    private val location = CenterLocation(this) { model }
    internal var streetMaps = osmStreetMaps
    internal var isOffline = {
        val manager = requireContext().getSystemService<ConnectivityManager>()
        val network = manager?.getNetworkCapabilities(manager.activeNetwork)
        network?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) != true
    }

    // Clinic directory setup
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentCenterListBinding.bind(view)
        binding.applyCenterInsets()
        val list = binding.centerList
        val nav = findNavController()
        val fromAid = arguments?.getBoolean("openRabiMap") == true
        val returnToMap = nav.getBackStackEntry(R.id.centers).savedStateHandle.remove<Boolean>("openRabiMap") == true
        if (returnToMap || (fromAid && savedInstanceState == null)) {
            model.clear()
            enterMap()
        }
        // First aid is also available before Home exists on the back stack.
        if (fromAid && runCatching { nav.getBackStackEntry(R.id.home) }.isFailure) {
            binding.bottomNavigation.root.isVisible = false
        } else {
            bindHomeNavigation(binding.bottomNavigation, list, R.id.centers)
        }
        val header = ViewCenterHeaderBinding.inflate(layoutInflater, list, false)
        val footer = ViewCenterStateBinding.inflate(layoutInflater, list, false)
        val map = binding.mapSurface
        val offline = ViewCenterOfflineBinding.inflate(layoutInflater, list, false)
        val offlineSection = DirectorySection(offline.root)
        val rows = CenterAdapter(::openClinic, { id ->
            model.select(id)
            showAction(ClinicAction.CONTACT)
        }, { id ->
            if (model.state.value.pins.any { it.id == id }) model.showResult(id)
            else {
                model.select(id)
                showAction(ClinicAction.DIRECTIONS)
            }
        })
        location.bind()
        list.itemAnimator = null
        val results = ConcatAdapter(rows, DirectorySection(footer.root))
        val sections = ConcatAdapter(DirectorySection(header.root), results)
        list.adapter = sections
        val back = requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, enabled = false) {
            model.backFromMap()
        }
        map.bindMap()
        binding.bottomNavigation.centersTab.setOnClickListener {
            if (model.state.value.mapMode) model.showMap(false) else list.scrollToPosition(0)
        }
        header.directoryTitle.bindTitle()
        header.bindFilters()
        offline.directoryTitle.bindTitle()
        offline.offlineRetry.setOnClickListener { model.refresh() }
        offline.offlineAid.setOnClickListener { openScreen(R.id.aid) }
        footer.centerRetry.setOnClickListener {
            if (model.state.value.missingTown) openMapSheet(MapSheet.NEAREST) else model.refresh()
        }
        footer.centerMaps.setOnClickListener { showOptions(maps = true) }
        footer.centerClear.setOnClickListener {
            model.clear()
            list.scrollToPosition(0)
        }
        val preferences = TownPreferences(requireContext())
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.open(preferences.selected)
                launch { model.watchTime() }
                launch { model.watchReports() }
                model.state.collect { state ->
                    val unavailable = state.failed && !state.stale && !state.loading && !state.mapMode
                    val adapter = if (unavailable && isOffline()) offlineSection else sections
                    if (list.adapter !== adapter) list.adapter = adapter
                    back.isEnabled = state.mapMode
                    val switching = map.root.isVisible != state.mapMode
                    list.isVisible = !state.mapMode
                    map.root.isVisible = state.mapMode
                    if (state.mapMode) {
                        map.render(state)
                        if (switching) map.root.revealClinic(0)
                    } else {
                        header.render(state)
                        header.renderLocation(state)
                        footer.render(state)
                        rows.submitList(state.rows)
                        if (switching) list.revealClinic(8)
                    }
                }
            }
        }
    }

    // Float controls inside safe edges
    private fun FragmentCenterListBinding.applyCenterInsets() {
        val density = resources.displayMetrics.density
        val nav = bottomNavigation.root
        val map = mapSurface
        val gap = (8 * density).roundToInt()
        val inset = resources.getDimensionPixelSize(R.dimen.home_nav_bottom_inset)
        val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsetsIgnoringVisibility(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val margin = (view.width - maxWidth) / 2
            val left = maxOf(bars.left, margin)
            val right = maxOf(bars.right, margin)
            val bottom = maxOf(bars.bottom, inset)
            nav.updateLayoutParams<MarginLayoutParams> {
                setMargins(left, 0, right, bottom)
            }
            centerList.updateLayoutParams<MarginLayoutParams> {
                setMargins(left, bars.top, right, bottom)
            }
            map.mapTop.updatePadding(left = left, top = bars.top, right = right)
            map.mapBottom.updateLayoutParams<MarginLayoutParams> {
                setMargins(left, 0, right, bottom + nav.measuredHeight + gap / 2)
            }
            insets
        }
        val adjustOverview = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val bottom = map.mapBottom.top + if (map.mapPanel.isVisible) map.osmCredit.top else 0
            map.clinicMap.setMapArea(map.mapTop.bottom, bottom)
        }
        map.mapTop.addOnLayoutChangeListener(adjustOverview)
        map.mapBottom.addOnLayoutChangeListener(adjustOverview)
        nav.addOnLayoutChangeListener { _, _, _, _, bottom, _, _, _, oldBottom ->
            if (bottom != oldBottom) {
                val reserve = maxOf((96 * density).roundToInt(), nav.height + gap)
                centerList.updatePadding(bottom = reserve)
                ViewCompat.requestApplyInsets(root)
            }
        }
        ViewCompat.requestApplyInsets(root)
    }

    override fun onResume() {
        super.onResume()
        location.resume()
    }

    override fun onDestroyView() {
        location.unbind()
        super.onDestroyView()
    }

    // Forget location after leaving Centers
    override fun onStop() {
        if (!requireActivity().isChangingConfigurations && !location.awaitingSettings &&
            model.state.value.trip.status != LocationStatus.PERMISSION) model.stopLocation()
        super.onStop()
    }

    // Open the matching clinic
    internal fun showResult(id: String) {
        val state = model.state.value
        if (state.pins.any { it.id == id }) model.showResult(id)
        else openClinic(id)
    }

    // Clinic details navigation
    private fun openClinic(id: String) {
        val args = Bundle().apply { putString("clinicId", id) }
        openScreen(R.id.clinic_details, args)
    }

    // Shared directory heading
    private fun ViewCenterTitleBinding.bindTitle() {
        ViewCompat.setAccessibilityHeading(centerHeading, true)
        centerRegion.setOnClickListener { openScreen(R.id.center_area_options) }
        centerInfo.setOnClickListener { showOptions(maps = false) }
    }

    // Directory filter controls
    private fun ViewCenterHeaderBinding.bindFilters() {
        val chevron = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_rabi_chevron_down)
        val size = (16 * resources.displayMetrics.density).roundToInt()
        chevron?.setBounds(0, 0, size, size)
        centerTown.setCompoundDrawablesRelative(null, null, chevron, null)
        centerTown.setOnClickListener { openScreen(R.id.center_area_options) }
        centerQuery.setOnClickListener { openClinicSearch() }
        centerErase.setOnClickListener { model.search("") }
        centerAbtc.setOnClickListener { model.toggleType(CenterType.ABTC) }
        centerRhu.setOnClickListener { model.toggleType(CenterType.RHU) }
        centerDay.setOnClickListener { model.toggleAllDay() }
        centerOpen.setOnClickListener { toggleOpen() }
        centerListMode.setOnClickListener { model.showMap(false) }
        centerMap.setOnClickListener { enterMap() }
        searchRow.setOnClickListener { openClinicSearch() }
        nearest.smallIcon(R.drawable.ic_rabi_crosshair)
        nearest.setOnClickListener {
            if (model.state.value.trip.tracking) model.stopLocation() else location.ensure(focus = false)
        }
        locationSettings.setOnClickListener { location.openSettings() }
    }

    internal fun toggleOpen() {
        model.toggleOpen()
        if (model.state.value.openOnly) location.ensure(focus = false)
    }

    // Single search sheet
    private fun openClinicSearch() {
        val tag = "clinicSearch"
        if (childFragmentManager.findFragmentByTag(tag) == null) {
            CenterSearchDialog().showNow(childFragmentManager, tag)
        }
    }

    // Single options sheet
    private fun showOptions(maps: Boolean) {
        val tag = "centerOptions"
        if (childFragmentManager.findFragmentByTag(tag) == null) {
            val dialog = CenterOptionsDialog.create(model.state.value.town?.name, maps)
            dialog.showNow(childFragmentManager, tag)
        }
    }

    // Active search filters
    private fun ViewCenterHeaderBinding.render(state: CenterListState) {
        centerListMode.isSelected = !state.mapMode
        centerMap.isSelected = state.mapMode
        centerQuery.isVisible = true
        val config = resources.configuration
        val compact = config.screenWidthDp < 360 || config.fontScale > 1.15f
        centerQuery.setHint(if (compact) R.string.search_hint else R.string.search_address)
        filterGroups.isVisible = true
        centerQuery.text = state.query
        centerErase.isVisible = state.query.isNotEmpty()
        centerTown.text = state.town?.name ?: getString(R.string.center_all)
        centerTown.isSelected = state.town != null
        centerOpen.isSelected = state.openOnly
        centerDay.isSelected = state.allDay
        val count = state.rows.size
        centerCount.text = resources.getQuantityString(R.plurals.clinic_count, count, count)
        centerAbtc.isSelected = state.type == CenterType.ABTC
        centerRhu.isSelected = state.type == CenterType.RHU
        staleNotice.isVisible = !state.mapMode && state.stale && state.rows.isNotEmpty()
    }

    // Map control bindings
    private fun ViewCenterMapBinding.bindMap() {
        val retry = MutableStateFlow(0)
        mapRefresh.setOnClickListener {
            if (clinicMap.isVisible) retry.value++
            model.refresh()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                launch {
                    model.state.map { it.mapMode && it.trip.position != null }
                        .distinctUntilChanged().collectLatest { visible ->
                            val point = model.state.value.trip.position
                            if (visible && point != null) clinicMap.watchHeading(point)
                        }
                }
                val mapMode = model.state.map { state -> state.mapMode }
                mapMode.distinctUntilChanged().collectLatest { active ->
                    if (!active) return@collectLatest
                    retry.collectLatest { startStreetMap() }
                }
            }
        }
        mapClear.setOnClickListener {
            if (model.state.value.missingTown) openMapSheet(MapSheet.NEAREST) else model.clear()
        }
        clinicMap.onPan = { model.pauseCamera() }
        myLocation.setOnClickListener { location.ensure(focus = true) }
        mapNearest.setOnClickListener { location.ensure(focus = true) }
        mapDay.setOnClickListener { model.toggleAllDay() }
        mapOpen.setOnClickListener { toggleOpen() }
        mapAbtc.setOnClickListener { model.toggleType(CenterType.ABTC) }
        mapRhu.setOnClickListener { model.toggleType(CenterType.RHU) }
        mapRegion.setOnClickListener { openScreen(R.id.center_area_options) }
        ViewCompat.setAccessibilityHeading(mapLabel, true)
        mapQuery.setOnClickListener { openClinicSearch() }
        mapAbout.setOnClickListener { showOptions(false) }
        mapList.setOnClickListener { model.showMap(false) }
        mapFilter.setOnClickListener { openMapSheet(MapSheet.FILTERS) }
        mapTown.setOnClickListener { openMapSheet(MapSheet.TOWNS) }
        findArea.setOnClickListener {
            if (model.state.value.overview) model.overview(false) else openScreen(R.id.center_area_options)
        }
        mapRecenter.setOnClickListener { model.overview(true) }
        mapBack.setOnClickListener { model.backFromMap() }
        mapAll.setOnClickListener { model.overview(true) }
        routeSteps.setOnClickListener { openMapSheet(MapSheet.STEPS) }
        routeFollow.setOnClickListener {
            if (model.state.value.trip.following) model.clearRoute() else model.followRoad()
        }
        mapLocationSettings.setOnClickListener { location.openSettings() }
        mapList.smallIcon(R.drawable.ic_center_list)
        mapQuery.smallIcon(R.drawable.ic_rabi_search)
        mapTown.smallIcon(R.drawable.ic_rabi_map_pin)
        val arrow = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_rabi_chevron_down)
        val side = (18 * resources.displayMetrics.density).roundToInt()
        arrow?.setBounds(0, 0, side, side)
        mapTown.setCompoundDrawablesRelative(mapTown.compoundDrawablesRelative[0], null, arrow, null)
        mapRecenter.smallIcon(R.drawable.ic_rabi_map_pin)
        findArea.smallIcon(R.drawable.ic_rabi_search)
        val config = resources.configuration
        if (config.screenWidthDp < 360 || config.fontScale > 1.15f) {
            if (config.screenWidthDp / config.fontScale < 234) pinActions.stackButtons()
            else {
                mapDirections.textSize = 13f
                mapCall.textSize = 13f
            }
            mapQuery.setHint(R.string.map_find)
            mapQuery.setPaddingRelative((6 * resources.displayMetrics.density).roundToInt(), 0, 0, 0)
            for (button in listOf(mapList, mapTown, findArea, mapRecenter)) {
                button.setCompoundDrawables(null, null, null, null)
            }
        }
        mapCall.setOnClickListener { showAction(ClinicAction.CONTACT) }
        mapDirections.setOnClickListener { showAction(ClinicAction.DIRECTIONS) }
        routeClear.setOnClickListener { model.clearRoute() }
        mapsFallback.setOnClickListener {
            val center = model.state.value.selectedRow?.center ?: return@setOnClickListener
            if (!openDestination(center)) {
                android.widget.Toast.makeText(root.context, R.string.aid_no_handler, android.widget.Toast.LENGTH_LONG).show()
            }
        }
        mapDetails.setOnClickListener { model.state.value.selectedId?.let(::openClinic) }

        // Clinic pin selection
        fun choose(id: String) {
            model.selectPin(id)
        }
        clinicMap.onChoose = { choices ->
            if (choices.size == 1) {
                choose(choices.single().id)
            } else {
                val counts = choices.groupingBy { clinic -> clinic.name }.eachCount()
                val labels = choices.map { clinic ->
                    if (counts[clinic.name] == 1) {
                        clinic.name
                    } else {
                        getString(R.string.center_area, clinic.address, clinic.name)
                    }
                }
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.map_group)
                    .setItems(labels.toTypedArray()) { _, index -> choose(choices[index].id) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    internal fun enterMap() {
        model.overview(false)
        model.showMap(true)
    }

    private fun openMapSheet(page: MapSheet) {
        if (childFragmentManager.findFragmentByTag("mapSheet") == null) {
            MapSheetDialog.create(page).showNow(childFragmentManager, "mapSheet")
        }
    }

    // Confirm the selected clinic action
    private fun showAction(action: ClinicAction) {
        val tag = "clinicAction"
        if (childFragmentManager.findFragmentByTag(tag) == null) {
            ClinicActionDialog.create(action).showNow(childFragmentManager, tag)
        }
    }

    private fun ViewCenterMapBinding.bindCredit() {
        osmCredit.setText(R.string.clinic_map_credit)
        osmCredit.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.map_overview_credit)
                .setPositiveButton(R.string.queue_close, null)
                .show()
        }
    }

    // Street map startup
    private suspend fun ViewCenterMapBinding.startStreetMap() {
        bindCredit()
        val connection = streetMaps.network(root.context)
        runMapSession(connection, create = { streetMaps.create(this, model.state) }) { live ->
            // Map height adjustment
            clinicMap.visibility = if (live) View.INVISIBLE else View.VISIBLE
            streetMap.interactive = live
            if (live) osmCredit.setText(R.string.osm_credit) else bindCredit()
        }
    }

    // Clinic map updates
    private fun ViewCenterMapBinding.render(state: CenterListState) {
        val pins = state.pins
        clinicMap.render(pins, state.selectedId, state.nearestId, state.trip)
        renderMapState(state)
    }

    // Explain the next location action
    private fun ViewCenterHeaderBinding.renderLocation(state: CenterListState) {
        val trip = state.trip
        nearest.isSelected = trip.tracking
        sortLabel.setText(if (trip.position != null) R.string.sort_distance else R.string.sort_town)
        nearest.contentDescription = getString(if (trip.tracking) R.string.stop_location else R.string.find_nearest)
        val message = when (trip.status) {
            LocationStatus.REQUEST, LocationStatus.PERMISSION, LocationStatus.FINDING -> R.string.location_finding
            LocationStatus.OFF -> R.string.pin_off
            LocationStatus.DENIED -> R.string.pin_denied
            LocationStatus.APPROXIMATE -> R.string.pin_imprecise
            LocationStatus.UNAVAILABLE -> R.string.pin_timeout
            LocationStatus.READY -> if (trip.road == null) R.string.pin_ready else null
            else -> null
        }
        locationNote.isVisible = message != null
        if (message != null) locationNote.setText(message)
        locationSettings.isVisible = trip.status in listOf(
            LocationStatus.OFF, LocationStatus.DENIED, LocationStatus.APPROXIMATE,
        )
    }

    // Directory status display
    private fun ViewCenterStateBinding.render(state: CenterListState) {
        val empty = state.rows.isEmpty()
        stateIcon.isVisible = empty && !state.loading
        stateIcon.setImageResource(if (state.failed) R.drawable.ic_rabi_wifi_off else R.drawable.ic_rabi_search)
        stateProgress.isVisible = state.loading
        stateTitle.isVisible = empty
        stateBody.isVisible = (empty && !state.loading) || state.stale
        val title = when {
            state.loading -> R.string.center_loading
            state.stale -> R.string.center_stale
            state.failed -> R.string.center_unavailable
            state.noMatches -> R.string.center_no_matches
            else -> R.string.center_empty
        }
        stateTitle.setText(title)
        val detail = when {
            state.stale -> R.string.center_stale_body
            state.failed -> R.string.center_offline_body
            state.noMatches -> R.string.center_no_matches_body
            else -> R.string.center_empty_body
        }
        stateBody.setText(detail)
        if (state.missingTown) {
            stateTitle.text = getString(R.string.clinic_missing_town, state.town?.name)
            stateBody.setText(R.string.clinic_missing_help)
        }
        centerRetry.isVisible = !state.loading
        centerRetry.setText(when {
            state.missingTown -> R.string.find_nearest
            state.failed -> R.string.town_retry
            else -> R.string.posts_refresh
        })
    }
}
