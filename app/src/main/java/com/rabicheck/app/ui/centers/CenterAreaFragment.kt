package com.rabicheck.app.ui.centers

import android.os.Bundle
import android.view.View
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
import com.rabicheck.app.databinding.FragmentCenterAreaBinding
import com.rabicheck.app.di.townRepository
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.ui.towns.bindTownChoice
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.towns.LocationViewModel
import kotlinx.coroutines.launch

class CenterAreaFragment : Fragment(R.layout.fragment_center_area) {
    private val centers by navGraphViewModels<CenterListViewModel>(R.id.onboarding)
    private val area by viewModels<LocationViewModel> {
        val lookup = DeviceTownLookup(requireContext().applicationContext, townRepository())
        viewModelFactory {
            initializer { LocationViewModel(lookup::find).apply { chooseTown(centers.state.value.town) } }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentCenterAreaBinding.bind(view)
        binding.root.applyOnboardingInsets()
        ViewCompat.setAccessibilityHeading(binding.areaTitle, true)
        binding.up.setOnClickListener { findNavController().popBackStack() }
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
                area.selectedTown.collect { town ->
                    binding.areaTown.text = town?.name ?: getString(R.string.location_region)
                }
            }
        }
    }
}
