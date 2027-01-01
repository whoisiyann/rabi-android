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
import java.net.URLEncoder

class FirstAidFragment : Fragment(R.layout.fragment_first_aid) {
    // Prepare first aid
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentFirstAidBinding.bind(view)
        binding.root.applyOnboardingInsets()
        binding.up.setOnClickListener { findNavController().popBackStack() }
        binding.washTimer.isVisible = arguments?.getBoolean("showTimer") == true
        binding.washTimer.setOnClickListener { openScreen(R.id.open_wash_timer) }
        binding.source.setOnClickListener { openRabiesSource() }
        binding.maps.setOnClickListener {
            val nav = findNavController()
            val previous = nav.previousBackStackEntry
            if (previous?.destination?.id == R.id.centers) {
                previous.savedStateHandle["openRabiMap"] = true
                nav.popBackStack()
            } else {
                openScreen(R.id.centers, Bundle().apply { putBoolean("openRabiMap", true) })
            }
        }
    }
}

// Bite clinic search
internal fun Fragment.openBiteCenterMap() {
    if (!tryOpenCenterMap(getString(R.string.center_abtc_name), null)) showLinkError()
}

// Service and area
internal fun Fragment.tryOpenCenterMap(service: String, town: String?): Boolean {
    val query = listOfNotNull(service, town, "Pangasinan", "Philippines").joinToString(" ")
    val encoded = URLEncoder.encode(query, "UTF-8")
    return tryOpenLink("https://www.google.com/maps/search/?api=1&query=$encoded")
}

// Open rabies information
internal fun Fragment.openRabiesSource() {
    openLink("https://www.who.int/news-room/fact-sheets/detail/rabies")
}

// Open external link
internal fun Fragment.openLink(url: String) {
    if (!tryOpenLink(url)) showLinkError()
}

internal fun Fragment.tryOpenLink(url: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: SecurityException) {
    false
}

private fun Fragment.showLinkError() {
    Toast.makeText(requireContext(), R.string.aid_no_handler, Toast.LENGTH_SHORT).show()
}
