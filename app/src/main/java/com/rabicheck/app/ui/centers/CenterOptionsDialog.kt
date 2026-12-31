package com.rabicheck.app.ui.centers

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogCenterOptionsBinding
import com.rabicheck.app.databinding.ViewCenterOptionBinding
import com.rabicheck.app.ui.onboarding.openScreen
import com.rabicheck.app.ui.onboarding.tryOpenCenterMap
import kotlin.math.roundToInt

class CenterOptionsDialog : DialogFragment(R.layout.dialog_center_options) {
    private var showingMaps = false
    private val town get() = requireArguments().getString(TOWN)

    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogCenterOptionsBinding.bind(view)
        showingMaps = (savedInstanceState ?: requireArguments()).getBoolean(MAPS)
        ViewCompat.setAccessibilityHeading(binding.sheetHeading.title, true)
        binding.root.setOnClickListener { dismiss() }
        binding.sheetHeading.close.setOnClickListener { dismiss() }
        binding.cancel.setOnClickListener { dismiss() }
        binding.bindOptions()
        binding.showPage()
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            binding.applyInsets(insets)
            insets
        }
    }

    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        window.setDimAmount(0.45f)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        requireView().doOnLayout { ViewCompat.requestApplyInsets(it) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(MAPS, showingMaps)
    }

    // Directory action rows
    private fun DialogCenterOptionsBinding.bindOptions() {
        locationOption.label.setText(R.string.center_location_options)
        locationOption.detail.setText(R.string.center_location_detail)
        locationOption.root.setOnClickListener {
            dismiss()
            requireParentFragment().openScreen(R.id.center_area_options)
        }
        rabiOption.label.setText(R.string.clinic_map_open)
        rabiOption.detail.setText(R.string.clinic_map_help)
        rabiOption.root.setOnClickListener {
            dismiss()
            (requireParentFragment() as CenterListFragment).enterMap()
        }

        mapsOption.label.setText(R.string.center_maps)
        mapsOption.detail.setText(if (town == null) R.string.center_maps_province else R.string.center_maps_detail)
        mapsOption.root.setOnClickListener {
            showingMaps = true
            showPage()
            ViewCompat.requestApplyInsets(root)
        }
        area.text = town ?: getString(R.string.location_region)
        abtcOption.bindService(
            R.string.center_abtc_name, R.string.center_abtc_detail,
            R.drawable.ic_rabi_add_square, R.color.rabi_green, R.color.rabi_mint,
        )
        rhuOption.bindService(
            R.string.center_rhu_name, R.string.center_rhu_detail,
            R.drawable.ic_rabi_map, R.color.rabi_blue, R.color.rabi_ice,
        )
        abtcOption.root.setOnClickListener { openMaps(R.string.center_abtc_name) }
        rhuOption.root.setOnClickListener { openMaps(R.string.center_rhu_name) }
    }

    // Replace current sheet
    private fun DialogCenterOptionsBinding.showPage() {
        val title = sheetHeading.title
        title.setText(if (showingMaps) R.string.center_maps_heading else R.string.center_info_heading)
        cancel.setText(if (showingMaps) R.string.center_maps_cancel else R.string.queue_close)
        services.isVisible = showingMaps
        about.isVisible = !showingMaps
        content.scrollTo(0, 0)
        ViewCompat.setAccessibilityPaneTitle(sheet, title.text)
    }

    // Explicit service selection
    private fun DialogCenterOptionsBinding.openMaps(@StringRes service: Int) {
        if (tryOpenCenterMap(getString(service), town)) {
            dismiss()
        } else {
            linkError.isVisible = true
        }
    }

    // Service row appearance
    private fun ViewCenterOptionBinding.bindService(
        @StringRes name: Int,
        @StringRes description: Int,
        @DrawableRes symbol: Int,
        @ColorRes tint: Int,
        @ColorRes background: Int,
    ) {
        root.background = null
        root.minimumHeight = (96 * resources.displayMetrics.density).roundToInt()
        label.setText(name)
        detail.setText(description)
        detail.textSize = 13f
        icon.isVisible = true
        icon.setImageResource(symbol)
        icon.setColorFilter(requireContext().getColor(tint))
        icon.backgroundTintList = ColorStateList.valueOf(requireContext().getColor(background))
        arrow.setImageResource(R.drawable.ic_rabi_external_link)
    }

    // Scrollable sheet bounds
    private fun DialogCenterOptionsBinding.applyInsets(insets: WindowInsetsCompat) {
        val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        val bars = insets.getInsets(edges)
        val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
        val side = maxOf(bars.left, bars.right, (root.width - maxWidth) / 2)
        val heightDp = if (showingMaps) 484 else 614
        val height = heightDp * resources.displayMetrics.density * resources.configuration.fontScale.coerceAtLeast(1f)
        val top = maxOf(bars.top, root.height - height.roundToInt())
        root.updatePadding(left = side, top = top, right = side)
        sheet.updatePadding(bottom = maxOf(bars.bottom, resources.getDimensionPixelSize(R.dimen.picker_bottom)))
    }

    companion object {
        private const val TOWN = "town"
        private const val MAPS = "maps"

        fun create(town: String?, maps: Boolean) = CenterOptionsDialog().apply {
            arguments = Bundle().apply {
                putString(TOWN, town)
                putBoolean(MAPS, maps)
            }
        }
    }
}
