package com.rabicheck.app.ui.centers

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.navGraphViewModels
import com.rabicheck.app.R
import com.rabicheck.app.databinding.DialogClinicActionBinding
import com.rabicheck.app.ui.onboarding.tryOpenCenterMap
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.centers.ClinicDetails
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

internal enum class ClinicAction { CONTACT, DIRECTIONS }

class ClinicActionDialog : DialogFragment(R.layout.dialog_clinic_action) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)
    private val directions get() = requireArguments().getBoolean(DIRECTIONS)

    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogClinicActionBinding.bind(view)
        binding.root.setOnClickListener { dismiss() }
        binding.sheetHeading.close.setOnClickListener { dismiss() }
        binding.cancel.setOnClickListener { dismiss() }
        val title = binding.sheetHeading.title
        title.setText(if (directions) R.string.detail_directions_heading else R.string.detail_contact_heading)
        ViewCompat.setAccessibilityHeading(title, true)
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            binding.applyInsets(insets)
            insets
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { state ->
                    val details = state.details
                    binding.actionConfirm.isEnabled = !state.loading
                    if (details == null || (directions && details.stale)) {
                        if (!state.loading) dismiss()
                    } else {
                        binding.render(details)
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val window = requireNotNull(requireDialog().window)
        window.setDimAmount(0.45f)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        requireView().doOnLayout { ViewCompat.requestApplyInsets(it) }
    }

    // Public contact confirmation
    private fun DialogClinicActionBinding.render(details: ClinicDetails) {
        val center = details.center
        val phone = details.phone
        val missing = !directions && phone == null
        actionIcon.setImageResource(if (directions) R.drawable.ic_rabi_map_pin else R.drawable.ic_rabi_phone)
        actionTitle.text = if (missing) getString(R.string.detail_no_contact) else center.name
        val destination = if (directions) center.address else phone ?: getString(R.string.detail_no_phone)
        if (actionValue.text.toString() != destination) actionError.isVisible = false
        actionValue.text = destination
        cancel.isVisible = !missing
        val (hint, button) = when {
            missing -> R.string.detail_no_phone_help to R.string.queue_close
            directions -> R.string.detail_map_help to R.string.detail_open_maps
            else -> R.string.detail_dial_help to R.string.detail_dial
        }
        actionHelp.setText(hint)
        actionConfirm.setText(button)
        actionConfirm.setOnClickListener {
            val state = model.state.value
            if (state.loading || state.details != details) return@setOnClickListener
            val opened = when {
                directions -> tryOpenCenterMap("${center.name} ${center.address}", center.town.name)
                phone != null -> openDialer(phone)
                else -> true
            }
            if (opened) {
                dismiss()
            } else {
                actionError.setText(if (directions) R.string.aid_no_handler else R.string.detail_no_dialer)
                actionError.isVisible = true
            }
        }
    }

    // Dialer without calling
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

    // Accessible sheet bounds
    private fun DialogClinicActionBinding.applyInsets(insets: WindowInsetsCompat) {
        val edges = WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        val bars = insets.getInsets(edges)
        val maxWidth = resources.getDimensionPixelSize(R.dimen.onboarding_max_width)
        val side = maxOf(bars.left, bars.right, (root.width - maxWidth) / 2)
        val height = 459 * resources.displayMetrics.density * resources.configuration.fontScale.coerceAtLeast(1f)
        root.updatePadding(left = side, top = maxOf(bars.top, root.height - height.roundToInt()), right = side)
        sheet.updatePadding(bottom = maxOf(bars.bottom, resources.getDimensionPixelSize(R.dimen.picker_bottom)))
    }

    companion object {
        private const val DIRECTIONS = "directions"

        internal fun create(action: ClinicAction) = ClinicActionDialog().apply {
            arguments = Bundle().apply { putBoolean(DIRECTIONS, action == ClinicAction.DIRECTIONS) }
        }
    }
}
