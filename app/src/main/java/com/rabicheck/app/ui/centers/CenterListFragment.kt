package com.rabicheck.app.ui.centers

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.forEach
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.navGraphViewModels
import androidx.recyclerview.widget.ConcatAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.R
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.databinding.FragmentCenterListBinding
import com.rabicheck.app.databinding.ViewCenterHeaderBinding
import com.rabicheck.app.databinding.ViewCenterStateBinding
import com.rabicheck.app.ui.home.bindHomeNavigation
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.onboarding.openBiteCenterMap
import com.rabicheck.app.ui.towns.bindTownChoice
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class CenterListFragment : Fragment(R.layout.fragment_center_list) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentCenterListBinding.bind(view)
        binding.root.applyOnboardingInsets(minBottomInset = R.dimen.home_nav_bottom_inset)
        val list = binding.centerList
        bindHomeNavigation(binding.bottomNavigation, list, R.id.centers)
        val header = ViewCenterHeaderBinding.inflate(layoutInflater, list, false)
        val footer = ViewCenterStateBinding.inflate(layoutInflater, list, false)
        val rows = CenterAdapter(model::select)
        list.itemAnimator = null
        list.adapter = ConcatAdapter(DirectorySection(header.root), rows, DirectorySection(footer.root))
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
                    header.render(state)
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
        bindTownChoice(centerTown, onOpen = { closeKeyboard() }, onChoice = model::chooseTown)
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
        centerListMode.isSelected = true
        centerInfo.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.center_info)
                .setMessage(R.string.center_info_body)
                .setPositiveButton(R.string.queue_close, null)
                .show()
        }
        centerMap.setOnClickListener { confirmMapSearch() }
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
        if (centerQuery.text.toString() != state.query) centerQuery.setText(state.query)
        centerErase.isVisible = state.query.isNotEmpty()
        centerTown.text = state.town?.name ?: getString(R.string.center_all)
        centerTown.isSelected = state.town != null
        centerOpen.isSelected = state.openOnly
        centerAbtc.isSelected = state.type == CenterType.ABTC
        centerRhu.isSelected = state.type == CenterType.RHU
        staleNotice.isVisible = state.stale && state.rows.isNotEmpty()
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
