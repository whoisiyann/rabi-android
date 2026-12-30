package com.rabicheck.app.ui.centers

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navGraphViewModels
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rabicheck.app.R
import com.rabicheck.app.ui.onboarding.openLink
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.data.model.VaccineStatus
import com.rabicheck.app.databinding.FragmentClinicDetailsBinding
import com.rabicheck.app.ui.onboarding.applyOnboardingInsets
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import com.rabicheck.app.viewmodel.centers.ClinicDetails
import kotlinx.coroutines.launch

class ClinicDetailsFragment : Fragment(R.layout.fragment_clinic_details) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = FragmentClinicDetailsBinding.bind(view)
        binding.root.applyOnboardingInsets(R.dimen.picker_bottom)
        binding.prepareViews()
        val id = requireNotNull(requireArguments().getString("clinicId"))
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.openDetails(id)
                launch { model.watchTime() }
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
        up.setOnClickListener { findNavController().popBackStack() }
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
        badges.orientation = LinearLayout.VERTICAL
        detailSupply.updateLayoutParams<LinearLayout.LayoutParams> {
            topMargin = marginStart
            marginStart = 0
        }
        detailActions.orientation = LinearLayout.VERTICAL
        for (button in listOf(detailMap, detailContact, detailDirections)) {
            button.updateLayoutParams<LinearLayout.LayoutParams> {
                width = MATCH_PARENT
                weight = 0f
                bottomMargin = marginEnd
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
        model.showMap(true)
        findNavController().popBackStack()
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
            detailPrimary.setText(R.string.town_retry)
            detailPrimary.setOnClickListener { model.refresh() }
            return
        }

        val center = details.center
        val context = root.context
        detailVerified.text = getString(R.string.center_area, context.clinicType(center), context.clinicSource(center))
        detailVerified.setOnClickListener {
            center.listing?.let { openLink(it.sourceUrl) }
        }
        detailVerified.isClickable = center.listing != null
        detailName.text = center.name
        detailAddress.text = center.address.ifBlank { getString(R.string.address_unknown) }
        detailTown.value.text = center.town.name
        detailPhone.value.text = details.phone ?: getString(R.string.detail_unavailable)
        val action = getString(R.string.detail_contact_action, center.name)
        detailPhone.root.contentDescription = getString(R.string.center_area, action, detailPhone.value.text)
        detailPhone.root.isEnabled = !state.loading
        detailContact.isEnabled = !state.loading
        detailDirections.isEnabled = !state.loading
        prepareSummary.isVisible = details.showSummary && !state.loading
        schedule.isVisible = center.listing == null
        listedHours.isVisible = center.listing != null
        listedHours.text = if (details.stale) getString(R.string.call_confirm) else context.scheduleLabel(center)
        schedule.showHours(if (details.stale) emptyMap() else center.hours)
        val update = details.status.report
        report.isVisible = update != null
        report.text = update?.let {
            val date = java.time.format.DateTimeFormatter.ofLocalizedDateTime(
                java.time.format.FormatStyle.MEDIUM, java.time.format.FormatStyle.SHORT,
            ).withLocale(resources.configuration.locales[0]).withZone(com.rabicheck.app.data.model.Center.MANILA)
            getString(R.string.center_report, date.format(it.reportedAt))
        }
        showStatus(details)
        showActions(details)
    }

    // Verified clinic status
    private fun FragmentClinicDetailsBinding.showStatus(details: ClinicDetails) {
        badges.isVisible = details.center.listing == null
        val rural = details.center.type == CenterType.RHU
        val open = details.status.open
        val stock = details.status.report?.status
        when (open) {
            true -> detailOpen.badge(R.string.center_open, Tone.GREEN)
            false -> detailOpen.badge(R.string.center_closed, Tone.BROWN)
            null -> detailOpen.badge(R.string.detail_unknown_hours, Tone.GRAY)
        }
        when {
            rural -> detailSupply.badge(R.string.center_rhu, Tone.BLUE, R.drawable.ic_rabi_map)
            stock == VaccineStatus.AVAILABLE -> detailSupply.badge(R.string.detail_available, Tone.GREEN)
            stock == VaccineStatus.OUT_OF_STOCK -> detailSupply.badge(R.string.detail_out, Tone.GOLD)
            stock == VaccineStatus.LIMITED -> detailSupply.badge(R.string.detail_limited, Tone.GOLD)
            stock == VaccineStatus.UNKNOWN -> detailSupply.badge(R.string.center_vaccine_unknown, Tone.GRAY)
            else -> detailSupply.badge(R.string.detail_unknown, Tone.GRAY)
        }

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
        val closed = details.status.open == false
        val noStock = details.status.report?.status == VaccineStatus.OUT_OF_STOCK
        val alternatives = closed || noStock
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
        detailPrimary.setText(primary)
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

    private fun TextView.badge(@StringRes label: Int, tone: Tone, @DrawableRes icon: Int? = null) {
        val ink = context.getColor(tone.ink)
        setText(label)
        setTextColor(ink)
        backgroundTintList = ColorStateList.valueOf(context.getColor(tone.fill))
        val symbol = icon ?: if (id == R.id.detail_open) R.drawable.ic_rabi_clock else R.drawable.ic_rabi_add_square
        val drawable = requireNotNull(AppCompatResources.getDrawable(context, symbol))
        val size = (14 * resources.displayMetrics.density).toInt()
        drawable.setBounds(0, 0, size, size)
        setCompoundDrawablesRelative(drawable, null, null, null)
        TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(ink))
    }
}
