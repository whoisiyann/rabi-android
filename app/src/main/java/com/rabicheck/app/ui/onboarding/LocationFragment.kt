package com.rabicheck.app.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.view.doOnLayout
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.fragment.findNavController
import com.rabicheck.app.R
import com.rabicheck.app.data.location.DeviceTownLookup
import com.rabicheck.app.data.repository.TownPreferences
import com.rabicheck.app.databinding.FragmentLocationBinding
import com.rabicheck.app.di.townRepository
import com.rabicheck.app.ui.towns.bindTownPicker
import com.rabicheck.app.viewmodel.towns.LocationState
import com.rabicheck.app.viewmodel.towns.LocationViewModel
import kotlinx.coroutines.launch

class LocationFragment : Fragment(R.layout.fragment_location) {
    private val model by viewModels<LocationViewModel> {
        val appContext = requireContext().applicationContext
        val lookup = DeviceTownLookup(appContext, townRepository())
        viewModelFactory { initializer { LocationViewModel(lookup::find) } }
    }
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) model.locate() else model.reset(denied = true)
    }

    // Prepare town selection
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentLocationBinding.bind(view)
        binding.root.applyOnboardingInsets()
        bindTownPicker(binding.manualLocation, binding.selectedTown) { model.reset() }
        val request = LocationPermissionDialog.REQUEST
        childFragmentManager.setFragmentResultListener(request, viewLifecycleOwner) { _, result ->
            if (result.getBoolean("allow")) {
                permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            } else {
                model.reset(denied = true)
            }
        }
        binding.allowLocation.setOnClickListener {
            val access = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
            if (access == PackageManager.PERMISSION_GRANTED) {
                model.locate()
            } else if (childFragmentManager.findFragmentByTag(request) == null) {
                LocationPermissionDialog().showNow(childFragmentManager, request)
            }
        }
        binding.continueSetup.setOnClickListener {
            model.reset()
            openScreen(R.id.getting_started)
        }
        binding.up.setOnClickListener { findNavController().popBackStack() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.uiState.collect { state -> binding.render(state) }
            }
        }
    }

    // Stop location search
    override fun onStop() {
        if (model.uiState.value == LocationState.Finding) model.reset()
        super.onStop()
    }

    // Show location result
    private fun FragmentLocationBinding.render(state: LocationState) {
        allowLocation.isEnabled = state != LocationState.Finding
        locationStatus.isVisible = state != LocationState.Idle
        val message = when (state) {
            LocationState.Idle -> return
            LocationState.Finding -> R.string.location_finding
            LocationState.Denied -> R.string.location_denied
            LocationState.Unavailable -> R.string.location_failed
            is LocationState.Located -> {
                TownPreferences(requireContext()).selected = state.town
                selectedTown.text = state.town.name
                R.string.location_detected
            }
        }
        locationStatus.setText(message)
        locationStatus.doOnLayout { status ->
            status.requestRectangleOnScreen(android.graphics.Rect(0, 0, status.width, status.height), true)
        }
    }
}
