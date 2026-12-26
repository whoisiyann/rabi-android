package com.rabicheck.app.ui.onboarding

import android.os.Bundle
import android.view.View
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentLocationBinding

class LocationFragment : Fragment(R.layout.fragment_location) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentLocationBinding.bind(view)
        binding.root.applyOnboardingInsets()
        binding.continueSetup.setOnClickListener { openScreen(R.id.getting_started) }
        binding.up.setOnClickListener { findNavController().popBackStack() }
    }
}
