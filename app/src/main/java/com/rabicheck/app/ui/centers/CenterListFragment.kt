package com.rabicheck.app.ui.centers

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import androidx.activity.addCallback
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.forEach
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.navGraphViewModels
import androidx.recyclerview.widget.ConcatAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.R
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.databinding.FragmentCenterListBinding
import com.rabicheck.app.databinding.ViewCenterHeaderBinding
import com.rabicheck.app.databinding.ViewCenterMapBinding
import com.rabicheck.app.databinding.ViewCenterStateBinding
import com.rabicheck.app.ui.home.bindHomeNavigation
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openBiteCenterMap
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

class CenterListFragment : Fragment(R.layout.fragment_center_list) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)
    internal var streetMaps = osmStreetMaps

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentCenterListBinding.bind(view)
        binding.root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
        val list = binding.centerList
        bindHomeNavigation(binding.bottomNavigation, list, R.id.centers)
        val header = ViewCenterHeaderBinding.inflate(layoutInflater, list, false)
        val footer = ViewCenterStateBinding.inflate(layoutInflater, list, false)
        val map = ViewCenterMapBinding.inflate(layoutInflater, list, false)
        val rows = CenterAdapter(model::select)
        list.itemAnimator = null
        val results = ConcatAdapter(rows, DirectorySection(footer.root))
        val mapSection = DirectorySection(map.root)
        val sections = ConcatAdapter(DirectorySection(header.root), results)
        list.adapter = sections
        val gutter = list.paddingLeft
        val back = requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, enabled = false) {
            model.showMap(false)
        }
        map.bindMap(list, header.root)
        map.mapList.setOnClickListener {
            val index = model.state.value.rows.indexOfFirst { it.expanded }
            model.showMap(false)
            if (index >= 0) list.post { list.scrollToPosition(index + 1) }
        }
        header.bindFilters()
        footer.centerRetry.setOnClickListener { model.refresh() }
        footer.centerMaps.setOnClickListener { confirmMapSearch() }
        footer.centerClear.setOnClickListener {
            model.clear()
            list.scrollToPosition(0)
        }
        val preferences = TownPreferences(requireContext())
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.open(preferences.selected)
                launch { model.watchTime() }
                model.state.collect { state ->
                    if (back.isEnabled != state.mapMode) {
                        back.isEnabled = state.mapMode
                        val inner = if (state.mapMode) gutter else 0
                        list.updatePadding(left = gutter - inner, right = gutter - inner)
                        header.root.updatePadding(left = inner, right = inner,
                            bottom = ((if (state.mapMode) 8 else 14) * resources.displayMetrics.density).roundToInt())
                        sections.removeAdapter(if (state.mapMode) results else mapSection)
                        sections.addAdapter(if (state.mapMode) mapSection else results)
                        list.scrollToPosition(0)
                    }
                    header.render(state)
                    if (state.mapMode) map.render(state)
                    footer.render(state)
                    rows.submitList(state.rows)
                }
            }
        }
    }

    private fun ViewCenterHeaderBinding.bindFilters() {
        ViewCompat.setAccessibilityHeading(centerHeading, true)
        val config = resources.configuration
        if (config.screenWidthDp < 360 || config.fontScale > 1.15f) {
            filterGroups.orientation = LinearLayout.VERTICAL
            filterGroups.forEach { group ->
                group.updateLayoutParams<LinearLayout.LayoutParams> {
                    width = ViewGroup.LayoutParams.MATCH_PARENT
                    weight = 0f
                }
            }
        }
        val chevron = AppCompatResources.getDrawable(requireContext(), R.drawable.ic_rabi_chevron_down)
        val size = (16 * resources.displayMetrics.density).roundToInt()
        chevron?.setBounds(0, 0, size, size)
        centerTown.setCompoundDrawablesRelative(null, null, chevron, null)
        val chooseArea = View.OnClickListener {
            closeKeyboard()
            openScreen(R.id.center_area_options)
        }
        centerTown.setOnClickListener(chooseArea)
        centerRegion.setOnClickListener(chooseArea)
        centerQuery.doAfterTextChanged { model.search(it.toString()) }
        centerQuery.setOnFocusChangeListener { _, focused ->
            centerQuery.setHint(if (focused) R.string.center_search else R.string.location_region)
        }
        centerQuery.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) closeKeyboard()
            action == EditorInfo.IME_ACTION_SEARCH
        }
        centerErase.setOnClickListener { centerQuery.text?.clear() }
        centerAbtc.setOnClickListener { model.toggleType(CenterType.ABTC) }
        centerRhu.setOnClickListener { model.toggleType(CenterType.RHU) }
        centerOpen.setOnClickListener { model.toggleOpen() }
        centerListMode.setOnClickListener { model.showMap(false) }
        centerInfo.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.center_info)
                .setMessage(R.string.center_info_body)
                .setPositiveButton(R.string.queue_close, null)
                .show()
        }
        centerMap.setOnClickListener {
            closeKeyboard()
            model.showMap(true)
        }
        mapSearch.setOnClickListener { confirmMapSearch() }
        searchRow.setOnClickListener {
            if (model.state.value.mapMode) confirmMapSearch()
            else {
                centerQuery.requestFocus()
                WindowCompat.getInsetsController(requireActivity().window, centerQuery).show(WindowInsetsCompat.Type.ime())
            }
        }
    }

    private fun confirmMapSearch() {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(R.string.center_map_info)
            .setPositiveButton(R.string.center_maps) { _, _ -> openBiteCenterMap() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun ViewCenterHeaderBinding.closeKeyboard() {
        WindowCompat.getInsetsController(requireActivity().window, centerQuery).hide(WindowInsetsCompat.Type.ime())
        centerQuery.clearFocus()
    }

    private fun ViewCenterHeaderBinding.render(state: CenterListState) {
        centerListMode.isSelected = !state.mapMode
        centerMap.isSelected = state.mapMode
        centerQuery.isVisible = !state.mapMode
        mapSearch.isVisible = state.mapMode
        filterGroups.isVisible = !state.mapMode
        if (centerQuery.text.toString() != state.query) centerQuery.setText(state.query)
        centerErase.isVisible = !state.mapMode && state.query.isNotEmpty()
        centerTown.text = state.town?.name ?: getString(R.string.center_all)
        centerTown.isSelected = state.town != null
        centerOpen.isSelected = state.openOnly
        centerAbtc.isSelected = state.type == CenterType.ABTC
        centerRhu.isSelected = state.type == CenterType.RHU
        staleNotice.isVisible = !state.mapMode && state.stale && state.rows.isNotEmpty()
    }

    private fun ViewCenterMapBinding.bindMap(list: RecyclerView, header: View) {
        clinicMap.limitHeight = { preferred, target ->
            val available = list.height - list.paddingTop - list.paddingBottom
            if (available > 0) {
                // Reserve one touch row for the OSM credit below the live map.
                streetMapHeight(preferred, available, header.height + target, target)
            } else preferred
        }
        val retry = MutableStateFlow(0)
        mapRefresh.setOnClickListener {
            if (clinicMap.isVisible) retry.value++
            model.refresh()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                model.state.map { it.mapMode }.distinctUntilChanged().collectLatest { active ->
                    if (!active) return@collectLatest
                    retry.collectLatest {
                        runMapSession(streetMaps.network(root.context), {
                            streetMaps.create(this@bindMap, model.state)
                        }) { live ->
                            // Keep the measured height when the SDK takes over.
                            clinicMap.visibility = if (live) View.INVISIBLE else View.VISIBLE
                            list.clipToPadding = live
                            streetMap.interactive = live
                            osmCredit.isVisible = live
                        }
                    }
                }
            }
        }
        mapClear.setOnClickListener { model.clear() }
        fun choose(id: String) {
            model.selectPin(id)
            root.doOnPreDraw {
                val bounds = android.graphics.Rect()
                mapBody.getDrawingRect(bounds)
                list.offsetDescendantRectToMyCoords(mapBody, bounds)
                val overlap = bounds.bottom - (list.height - list.paddingBottom)
                if (overlap > 0) list.scrollBy(0, overlap)
            }
        }
        clinicMap.onChoose = { choices ->
            if (choices.size == 1) {
                choose(choices.single().id)
            } else {
                val counts = choices.groupingBy { it.name }.eachCount()
                val labels = choices.map {
                    if (counts[it.name] == 1) it.name else getString(R.string.center_area, it.address, it.name)
                }
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.map_group)
                    .setItems(labels.toTypedArray()) { _, i -> choose(choices[i].id) }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun ViewCenterMapBinding.render(state: CenterListState) {
        val pins = state.pins
        val selected = pins.find { it.id == state.selectedId }
        clinicMap.render(pins, state.selectedId)
        mapProgress.isVisible = state.loading
        val message = when {
            state.loading && pins.isEmpty() -> R.string.center_loading to R.string.map_note
            state.stale -> R.string.center_stale to R.string.center_stale_body
            state.failed -> R.string.center_unavailable to R.string.center_offline_body
            state.noMatches -> R.string.center_no_matches to R.string.center_no_matches_body
            state.rows.isEmpty() -> R.string.center_empty to R.string.center_empty_body
            pins.isEmpty() -> R.string.map_no_points to R.string.map_no_points_body
            else -> R.string.map_tap to R.string.map_note
        }
        mapTitle.text = selected?.name ?: getString(message.first)
        mapBody.text = selected?.address ?: getString(message.second)
        mapMissing.isVisible = pins.isNotEmpty() && pins.size < state.rows.size
        mapList.isVisible = selected != null || pins.isEmpty()
        mapClear.isVisible = state.query.isNotEmpty() || state.town != null || state.openOnly || state.type != null
        mapRefresh.isVisible = !state.loading
        mapRefresh.setText(if (state.failed) R.string.town_retry else R.string.posts_refresh)
    }

    private fun ViewCenterStateBinding.render(state: CenterListState) {
        val empty = state.rows.isEmpty()
        stateIcon.isVisible = empty && !state.loading
        stateIcon.setImageResource(if (state.failed) R.drawable.ic_rabi_wifi_off else R.drawable.ic_rabi_search)
        stateProgress.isVisible = state.loading
        stateTitle.isVisible = empty
        stateBody.isVisible = (empty && !state.loading) || state.stale
        stateTitle.setText(when {
            state.loading -> R.string.center_loading
            state.stale -> R.string.center_stale
            state.failed -> R.string.center_unavailable
            state.noMatches -> R.string.center_no_matches
            else -> R.string.center_empty
        })
        stateBody.setText(when {
            state.stale -> R.string.center_stale_body
            state.failed -> R.string.center_offline_body
            state.noMatches -> R.string.center_no_matches_body
            else -> R.string.center_empty_body
        })
        centerRetry.isVisible = !state.loading
        centerRetry.setText(if (state.failed) R.string.town_retry else R.string.posts_refresh)
    }
}
