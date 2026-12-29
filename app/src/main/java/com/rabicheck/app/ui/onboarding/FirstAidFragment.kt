package com.rabicheck.app.ui.onboarding

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.rabicheck.app.R
import com.rabicheck.app.databinding.FragmentFirstAidBinding

class FirstAidFragment : Fragment(R.layout.fragment_first_aid) {
    // Prepare first aid
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentFirstAidBinding.bind(view)
        binding.root.applyOnboardingInsets()
        binding.up.setOnClickListener { findNavController().popBackStack() }
        binding.washTimer.isVisible = arguments?.getBoolean("showTimer") == true
        binding.washTimer.setOnClickListener { openScreen(R.id.open_wash_timer) }
        binding.source.setOnClickListener { openRabiesSource() }
        binding.maps.setOnClickListener { openBiteCenterMap() }
    }
}

// Search for bite clinics
internal fun Fragment.openBiteCenterMap() {
    openLink(
        "https://www.google.com/maps/search/?api=1" +
            "&query=Animal+Bite+Treatment+Center+Pangasinan+Philippines",
    )
}

// Open rabies information
internal fun Fragment.openRabiesSource() {
    openLink("https://www.who.int/news-room/fact-sheets/detail/rabies")
}

// Open external link
internal fun Fragment.openLink(url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri())
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(requireContext(), R.string.aid_no_handler, Toast.LENGTH_SHORT).show()
    }
}
