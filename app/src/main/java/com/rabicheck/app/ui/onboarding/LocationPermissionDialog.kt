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
    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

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
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val vertical = maxOf(bars.top, bars.bottom)
            root.updatePadding(bars.left, vertical, bars.right, vertical)
            insets
        }
    }

    private fun answer(granted: Boolean) {
        parentFragmentManager.setFragmentResult(REQUEST, Bundle().apply { putBoolean("allow", granted) })
        dismiss()
    }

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

        fun forSearchArea() = LocationPermissionDialog().apply {
            arguments = Bundle().apply { putBoolean(SEARCH_AREA, true) }
        }
    }
}
