package com.rabicheck.app.ui.centers

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.MarginLayoutParams
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.navGraphViewModels
import androidx.navigation.fragment.findNavController
import com.rabicheck.app.BuildConfig
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.ui.onboarding.tryOpenLink
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogClinicActionBinding
import com.rabicheck.app.ui.onboarding.tryOpenCenterMap
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.centers.ClinicDetails
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal enum class ClinicAction { CONTACT, DIRECTIONS }

class ClinicActionDialog : DialogFragment(R.layout.dialog_clinic_action) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)
    private val directions get() = requireArguments().getBoolean(DIRECTIONS)

    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

    // Set up the clinic options
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogClinicActionBinding.bind(view)
        binding.prepareSheet()
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            binding.applyInsets(insets)
            insets
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { state -> binding.render(state) }
            }
        }
    }

    // Choose directions or phone details
    private fun DialogClinicActionBinding.prepareSheet() {
        root.setOnClickListener { dismiss() }
        sheetHeading.close.setOnClickListener { dismiss() }
        cancel.setOnClickListener { dismiss() }
        ViewCompat.setAccessibilityHeading(sheetHeading.title, true)

        contact.isVisible = !directions
        destination.root.isVisible = directions
        if (!directions) {
            sheetHeading.title.setText(R.string.detail_contact_heading)
            return
        }

        sheetHeading.title.setText(R.string.detail_directions_heading)
        actionConfirm.setText(R.string.detail_open_maps)
        cancel.setText(R.string.detail_map_cancel)
        cancel.textSize = 15f
        val margin = resources.getDimensionPixelSize(R.dimen.directions_button_inset)
        actionConfirm.updateLayoutParams<MarginLayoutParams> {
            marginStart = margin
            marginEnd = margin
        }
        cancel.updateLayoutParams<MarginLayoutParams> { bottomMargin = margin }
    }

    // Wait for the latest clinic
    private fun DialogClinicActionBinding.render(state: CenterListState) {
        actionConfirm.isEnabled = !state.loading
        routeConfirm.isEnabled = !state.loading
        val details = currentClinic(state)
        if (details == null || (directions && details.stale)) {
            if (!state.loading) dismiss()
            return
        }

        if (directions) {
            showDirections(details)
        } else {
            showContact(details)
        }
    }

    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        window.setDimAmount(0.45f)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        requireView().doOnLayout { ViewCompat.requestApplyInsets(it) }
    }

    // Show where Maps will search
    private fun DialogClinicActionBinding.showDirections(details: ClinicDetails) {
        val center = details.center
        val town = getString(R.string.detail_map_town, center.town.name)
        val nameChanged = destination.clinicName.text.toString() != center.name
        val townChanged = destination.clinicTown.text.toString() != town
        if (nameChanged || townChanged) {
            actionError.isVisible = false
        }
        destination.clinicName.text = center.name
        destination.clinicTown.text = town
        val hasPoint = center.point != null
        routeConfirm.isVisible = hasPoint
        destination.routeNotice.text = if (hasPoint) {
            val service = java.net.URI(BuildConfig.OSRM_BASE_URL).host
            getString(R.string.route_notice, service)
        } else {
            getString(R.string.pin_missing)
        }
        routeConfirm.setOnClickListener {
            if (!canConfirm(details)) return@setOnClickListener
            model.startDirections(center)
            val parent = requireParentFragment()
            dismiss()
            if (parent is ClinicDetailsFragment) parent.findNavController().popBackStack()
        }
        actionConfirm.setOnClickListener {
            if (!canConfirm(details)) return@setOnClickListener
            val opened = openDestination(center)
            finishAction(opened, R.string.aid_no_handler)
        }
    }

    // Show the current phone number
    private fun DialogClinicActionBinding.showContact(details: ClinicDetails) {
        val phone = details.phone
        val number = phone ?: getString(R.string.detail_no_phone)
        if (actionValue.text.toString() != number) actionError.isVisible = false
        actionValue.text = number
        cancel.isVisible = phone != null
        if (phone == null) {
            actionTitle.setText(R.string.detail_no_contact)
            actionHelp.setText(R.string.detail_no_phone_help)
            actionConfirm.setText(R.string.queue_close)
            actionConfirm.setOnClickListener { dismiss() }
            return
        }

        actionTitle.text = details.center.name
        actionHelp.setText(R.string.detail_dial_help)
        actionConfirm.setText(R.string.detail_dial)
        actionConfirm.setOnClickListener {
            if (!canConfirm(details)) return@setOnClickListener
            finishAction(openDialer(phone), R.string.detail_no_dialer)
        }
    }

    // Check for updates before opening
    private fun canConfirm(details: ClinicDetails): Boolean {
        val state = model.state.value
        return !state.loading && currentClinic(state) == details
    }

    // Find the currently selected clinic
    private fun currentClinic(state: CenterListState): ClinicDetails? {
        if (requireParentFragment() is ClinicDetailsFragment) return state.details
        val row = state.selectedRow ?: return null
        return ClinicDetails(row.center, row.status, state.stale)
    }

    // Show an error if needed
    private fun DialogClinicActionBinding.finishAction(opened: Boolean, @StringRes error: Int) {
        if (opened) {
            dismiss()
        } else {
            actionError.setText(error)
            actionError.isVisible = true
        }
    }

    // Open the phone without calling
    private fun openDialer(phone: String): Boolean {
        val digits = phone.filter { it.isDigit() || it == '+' }
        val target = Uri.fromParts("tel", digits, null)
        return try {
            startActivity(Intent(Intent.ACTION_DIAL, target))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    // Leave room for phone controls
    private fun DialogClinicActionBinding.applyInsets(insets: WindowInsetsCompat) {
        val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        val bars = insets.getInsets(edges)
        val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
        val side = maxOf(bars.left, bars.right, (root.width - maxWidth) / 2)
        val height = if (directions) R.dimen.directions_sheet_height else R.dimen.contact_sheet_height
        val fontScale = resources.configuration.fontScale.coerceAtLeast(1f)
        val extra = if (routeConfirm.isVisible) resources.getDimension(R.dimen.directions_outside_space) * 3 else 0f
        val sheetHeight = ((resources.getDimension(height) + extra) * fontScale).roundToInt()
        // Keep space to tap outside
        val outside = if (directions) resources.getDimensionPixelSize(R.dimen.directions_outside_space) else 0
        val top = maxOf(bars.top + outside, root.height - sheetHeight)
        root.updatePadding(left = side, top = top, right = side)
        sheet.updatePadding(bottom = maxOf(bars.bottom, resources.getDimensionPixelSize(R.dimen.picker_bottom)))
    }

    companion object {
        private const val DIRECTIONS = "directions"

        internal fun create(action: ClinicAction) = ClinicActionDialog().apply {
            arguments = Bundle().apply { putBoolean(DIRECTIONS, action == ClinicAction.DIRECTIONS) }
        }
    }
}

// Share only the public destination
internal fun androidx.fragment.app.Fragment.openDestination(center: Center): Boolean {
    val point = center.point
    if (point == null) {
        val address = listOf(center.name, center.address).filter { it.isNotBlank() }.joinToString(" ")
        return tryOpenCenterMap(address, center.town.name)
    }
    val destination = Uri.encode("${point.latitude},${point.longitude}")
    return tryOpenLink("https://www.google.com/maps/dir/?api=1&destination=$destination&travelmode=driving")
}
