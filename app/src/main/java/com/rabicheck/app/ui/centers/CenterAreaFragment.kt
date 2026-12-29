package com.rabicheck.app.ui.centers

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.findNavController
import androidx.navigation.navGraphViewModels
import com.rabicheck.app.R
import com.rabicheck.app.data.location.DeviceTownLookup
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.databinding.FragmentCenterAreaBinding
import com.rabicheck.app.di.townRepository
import com.rabicheck.app.ui.onboarding.LocationPermissionDialog
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.towns.bindTownChoice
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.towns.LocationState
import com.rabicheck.app.viewmodel.towns.LocationViewModel
import kotlinx.coroutines.launch

class CenterAreaFragment : Fragment(R.layout.fragment_center_area) {
    private val centers by navGraphViewModels<CenterListViewModel>(R.id.onboarding)
    private val area by viewModels<LocationViewModel> {
        val lookup = DeviceTownLookup(requireContext().applicationContext, townRepository())
        viewModelFactory {
            initializer {
                val selection = LocationViewModel(lookup::find)
                selection.chooseTown(centers.state.value.town)
                selection
            }
        }
    }

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if (allowed) area.locate() else area.reset(denied = true)
    }

    // Check location permission
    private fun hasAccess() = ContextCompat.checkSelfPermission(
        requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    // Prepare area selection
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Restore home town first
        val savedTown = TownPreferences(requireContext()).selected
        centers.syncHome(savedTown)
        val binding = FragmentCenterAreaBinding.bind(view)
        binding.root.applyOnboardingInsets()
        ViewCompat.setAccessibilityHeading(binding.areaTitle, true)
        binding.up.setOnClickListener { findNavController().popBackStack() }
        val request = LocationPermissionDialog.REQUEST
        childFragmentManager.setFragmentResultListener(request, viewLifecycleOwner) { _, result ->
            if (result.getBoolean("allow")) permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            else area.reset(denied = true)
        }
        binding.areaLocate.tooltipText = getString(R.string.area_locate)
        binding.areaLocate.setOnClickListener {
            if (hasAccess()) area.locate()
            else if (childFragmentManager.findFragmentByTag(request) == null) {
                LocationPermissionDialog.forSearchArea().showNow(childFragmentManager, request)
            }
        }
        bindTownChoice(binding.areaPicker, onOpen = { area.reset() }, onChoice = area::chooseTown)
        binding.areaApply.setOnClickListener {
            centers.chooseTown(area.selectedTown.value)
            findNavController().popBackStack()
        }
        binding.areaAll.setOnClickListener {
            centers.clear()
            findNavController().popBackStack()
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    area.uiState.collect { state -> binding.render(state) }
                }
                area.selectedTown.collect { town ->
                    binding.areaTown.text = town?.name ?: getString(R.string.location_region)
                }
            }
        }
    }

    // Stop location search
    override fun onStop() {
        if (area.uiState.value == LocationState.Finding) area.reset()
        super.onStop()
    }

    // Show location status
    private fun FragmentCenterAreaBinding.render(state: LocationState) {
        areaLocate.isEnabled = state != LocationState.Finding
        val (title, detail) = when (state) {
            LocationState.Idle -> {
                val label = if (hasAccess()) R.string.area_locate else R.string.area_off
                label to R.string.area_help
            }
            LocationState.Finding -> R.string.location_finding to R.string.area_help
            LocationState.Denied -> R.string.area_off to R.string.location_denied
            LocationState.Unavailable -> R.string.area_unavailable to R.string.location_failed
            is LocationState.Located -> R.string.area_found to R.string.location_detected
        }
        areaStatus.setText(title)
        areaHelp.setText(detail)
    }
}
