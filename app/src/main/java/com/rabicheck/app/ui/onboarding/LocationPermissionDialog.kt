package com.rabicheck.app.ui.onboarding

import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogLocationPermissionBinding

class LocationPermissionDialog : DialogFragment(R.layout.dialog_location_permission) {
    // Choose dialog theme
    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

    // Show permission options
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogLocationPermissionBinding.bind(view)
        if (arguments?.getBoolean(SEARCH_AREA) == true) {
            binding.permissionTitle.setText(R.string.area_permission_title)
            binding.permissionDescription.setText(R.string.area_permission)
            binding.grant.setText(R.string.area_allow)
        }
        binding.grant.setOnClickListener { answer(true) }
        binding.deny.setOnClickListener { answer(false) }
        binding.backdrop.setOnClickListener { dismiss() }
        ViewCompat.setOnApplyWindowInsetsListener(view) { root, insets ->
            val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            val bars = insets.getInsets(edges)
            val vertical = maxOf(bars.top, bars.bottom)
            root.updatePadding(bars.left, vertical, bars.right, vertical)
            insets
        }
    }

    // Return permission choice
    private fun answer(granted: Boolean) {
        val result = Bundle()
        result.putBoolean("allow", granted)
        parentFragmentManager.setFragmentResult(REQUEST, result)
        dismiss()
    }

    // Size permission dialog
    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.setDimAmount(0.46f)
        ViewCompat.requestApplyInsets(requireView())
    }

    companion object {
        const val REQUEST = "locationPermission"
        private const val SEARCH_AREA = "searchArea"

        // Request search area permission
        fun forSearchArea(): LocationPermissionDialog {
            val dialog = LocationPermissionDialog()
            val options = Bundle()
            options.putBoolean(SEARCH_AREA, true)
            dialog.arguments = options
            return dialog
        }
    }
}
