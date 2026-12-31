package com.rabicheck.app.ui.centers

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.navGraphViewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.R
import com.rabicheck.app.ui.onboarding.openLink
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.VaccineStatus
import com.rabicheck.app.databinding.FragmentClinicDetailsBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.centers.ClinicDetails
import kotlinx.coroutines.launch

class ClinicDetailsFragment : BottomSheetDialogFragment(R.layout.fragment_clinic_details) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)

    private val clinicId get() = requireNotNull(requireArguments().getString("clinicId"))

    // Leave the directory visible underneath
    override fun onStart() {
        super.onStart()
        val sheet = requireDialog() as BottomSheetDialog
        sheet.window?.setDimAmount(0.45f)
        sheet.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)?.background = null
        sheet.setDismissWithAnimation(android.animation.ValueAnimator.areAnimatorsEnabled())
        sheet.behavior.apply {
            maxHeight = (resources.configuration.screenHeightDp * resources.displayMetrics.density * 0.88f).toInt()
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    override fun onDestroyView() {
        model.closeDetails(clinicId)
        super.onDestroyView()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentClinicDetailsBinding.bind(view)
        binding.prepareViews()
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.openDetails(clinicId)
                model.state.collect { binding.render(it) }
            }
        }
    }

    // Detail screen controls
    private fun FragmentClinicDetailsBinding.prepareViews() {
        ViewCompat.setAccessibilityHeading(detailTitle, true)
        ViewCompat.setAccessibilityHeading(detailName, true)
        val config = resources.configuration
        if (config.screenWidthDp < 350 || config.fontScale > 1.15f) {
            stackControls()
        }
        up.setOnClickListener { dismiss() }
        publicHours.label.setText(R.string.detail_hours)
        publicHours.icon.setImageResource(R.drawable.ic_rabi_clock)
        detailTown.label.setText(R.string.detail_town)
        detailTown.icon.setImageResource(R.drawable.ic_rabi_map_pin)
        detailPhone.label.setText(R.string.detail_phone)
        detailPhone.icon.setImageResource(R.drawable.ic_rabi_phone)
        detailPhone.root.setOnClickListener { openAction(ClinicAction.CONTACT) }
        detailContact.setOnClickListener { openAction(ClinicAction.CONTACT) }
        detailDirections.setOnClickListener { openAction(ClinicAction.DIRECTIONS) }
        detailMap.setOnClickListener { returnToMap() }
        prepareSummary.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.detail_summary)
                .setMessage(R.string.detail_summary_help)
                .setPositiveButton(R.string.queue_close, null)
                .show()
        }
    }

    private fun FragmentClinicDetailsBinding.stackControls() {
        detailActions.orientation = LinearLayout.VERTICAL
        for (button in listOf(detailMap, detailContact, detailDirections)) {
            button.updateLayoutParams<LinearLayout.LayoutParams> {
                width = MATCH_PARENT
                weight = 0f
                bottomMargin = (6 * resources.displayMetrics.density).toInt()
                marginStart = 0
                marginEnd = 0
            }
        }
    }

    private fun openAction(action: ClinicAction) {
        val tag = "clinicAction"
        if (childFragmentManager.findFragmentByTag(tag) == null) {
            ClinicActionDialog.create(action).showNow(childFragmentManager, tag)
        }
    }

    private fun returnToMap() {
        val details = model.state.value.details
        if (details == null || details.stale || details.status.open == false ||
            details.status.report?.status == VaccineStatus.OUT_OF_STOCK) {
            model.showMap(true)
        } else model.showResult(details.center.id)
        dismiss()
    }

    // Loading and withdrawal
    private fun FragmentClinicDetailsBinding.render(state: CenterListState) {
        val details = state.details
        detailContent.isVisible = details != null
        detailMessage.isVisible = details == null
        detailActions.isVisible = details != null
        detailPrimary.isVisible = !state.loading || details != null
        detailPrimary.isEnabled = !state.loading
        if (details == null) {
            val message = when {
                state.loading -> R.string.center_loading
                state.failed -> R.string.center_unavailable
                else -> R.string.detail_removed
            }
            detailMessage.setText(message)
            detailPrimary.icon = null
            detailPrimary.setText(R.string.town_retry)
            detailPrimary.setOnClickListener { model.refresh() }
            return
        }

        val center = details.center
        val context = root.context
        val listed = center.listing != null
        detailTitle.setText(if (listed) R.string.clinic_details_heading else R.string.detail_title)
        visitQuestions.isVisible = !listed
        notice.isVisible = !listed || details.stale
        detailAddress.setTextColor(context.getColor(R.color.rabi_brown))
        detailTown.label.setText(if (listed) R.string.clinic_address else R.string.detail_town)
        detailVerified.text = if (listed) {
            context.clinicSource(center) + "\n" + getString(R.string.clinic_accreditation)
        } else context.clinicSource(center)
        detailVerified.setOnClickListener {
            center.listing?.let { openLink(it.sourceUrl) }
        }
        detailVerified.isClickable = center.listing != null
        detailName.text = center.name
        val address = center.address.ifBlank { getString(R.string.address_unknown) }
        detailAddress.text = if (listed) context.clinicType(center) else address
        detailTown.value.text = if (listed) address else center.town.name
        detailPhone.value.text = details.phone ?: getString(R.string.detail_unavailable)
        val action = getString(R.string.detail_contact_action, center.name)
        detailPhone.root.contentDescription = getString(R.string.center_area, action, detailPhone.value.text)
        detailPhone.root.isEnabled = !state.loading
        detailContact.isEnabled = !state.loading
        detailDirections.isEnabled = !state.loading
        prepareSummary.isVisible = details.showSummary && !state.loading
        schedule.isVisible = center.listing == null
        verifiedHours.isVisible = !listed
        publicHours.root.isVisible = listed
        publicHours.value.text = if (details.stale) getString(R.string.call_confirm) else context.scheduleLabel(center)
        schedule.showHours(if (details.stale) emptyMap() else center.hours)
        report.showReport(details.status, includeNote = true)
        showStatus(details)
        showActions(details)
    }

    // Verified clinic status
    private fun FragmentClinicDetailsBinding.showStatus(details: ClinicDetails) {
        detailOpen.isVisible = details.center.listing == null
        val rural = details.center.type == CenterType.RHU
        val open = details.status.open
        val stock = details.status.report?.status
        when (open) {
            true -> detailOpen.badge(R.string.center_open, Tone.GREEN)
            false -> detailOpen.badge(R.string.center_closed, Tone.BROWN)
            null -> detailOpen.badge(R.string.detail_unknown_hours, Tone.GRAY)
        }
        detailSupply.showStock(details.status)

        val tone = when {
            details.stale || open == false || stock == VaccineStatus.OUT_OF_STOCK -> Tone.GOLD
            rural -> Tone.BLUE
            else -> Tone.BROWN
        }
        notice.backgroundTintList = ColorStateList.valueOf(requireContext().getColor(tone.fill))
        noticeIcon.setColorFilter(requireContext().getColor(tone.ink))
        val (title, body) = when {
            details.stale -> R.string.center_stale to R.string.center_stale_body
            details.showSummary -> R.string.detail_online to R.string.detail_online_body
            else -> R.string.detail_notice to R.string.detail_notice_body
        }
        noticeTitle.setText(title)
        noticeBody.setText(body)
    }

    // Clinic action priority
    private fun FragmentClinicDetailsBinding.showActions(details: ClinicDetails) {
        val listed = details.center.listing != null && !details.stale
        val split = listed && detailActions.orientation == LinearLayout.HORIZONTAL
        val gap = if (split) (8 * resources.displayMetrics.density).toInt() else 0
        if ((detailMap.layoutParams as LinearLayout.LayoutParams).marginEnd != gap) {
            detailMap.updateLayoutParams<LinearLayout.LayoutParams> { marginEnd = gap }
        }
        if (listed) {
            detailPrimary.isVisible = false
            detailMap.isVisible = true
            detailMap.isEnabled = !model.state.value.loading
            val mapped = details.center.point != null
            detailMap.setText(if (mapped) R.string.clinic_map_view else R.string.clinic_no_pin)
            detailMap.setOnClickListener {
                if (mapped) returnToMap() else openAction(ClinicAction.DIRECTIONS)
            }
            detailContact.isVisible = true
            detailDirections.isVisible = false
            detailContact.showPhone(details.phone != null)
            return
        }
        val closed = details.status.open == false
        val noStock = details.status.report?.status == VaccineStatus.OUT_OF_STOCK
        val alternatives = closed || noStock
        detailContact.showPhone(details.phone != null)
        detailContact.isVisible = alternatives
        detailDirections.isVisible = alternatives
        detailMap.isVisible = !alternatives
        val primary = when {
            details.stale -> R.string.town_retry
            closed -> R.string.detail_other
            noStock -> R.string.detail_find_another
            details.center.point != null -> R.string.detail_directions
            else -> R.string.detail_search
        }
        if (primary == R.string.detail_directions) {
            detailPrimary.showAction(primary, R.drawable.ic_clinic_directions)
        } else {
            detailPrimary.setText(primary)
            detailPrimary.icon = null
        }
        detailPrimary.setOnClickListener {
            when {
                details.stale -> model.refresh()
                alternatives -> returnToMap()
                else -> openAction(ClinicAction.DIRECTIONS)
            }
        }
    }

    private enum class Tone(@ColorRes val ink: Int, @ColorRes val fill: Int) {
        GREEN(R.color.rabi_green, R.color.rabi_mint),
        BROWN(R.color.rabi_brown, R.color.rabi_soft),
        GRAY(R.color.rabi_sub, R.color.rabi_panel),
        GOLD(R.color.rabi_ochre, R.color.rabi_butter),
        BLUE(R.color.rabi_blue, R.color.rabi_ice),
    }

    private fun TextView.badge(@StringRes label: Int, tone: Tone) {
        setText(label)
        setTextColor(context.getColor(tone.ink))
        backgroundTintList = ColorStateList.valueOf(context.getColor(tone.fill))
        smallIcon(R.drawable.ic_rabi_clock)
    }
}
