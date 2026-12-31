package com.rabicheck.app.ui.centers

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.rabicheck.app.R
import com.rabicheck.app.data.model.Center
import com.rabicheck.app.databinding.ItemCenterBinding
import com.rabicheck.app.viewmodel.centers.CenterRow
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// Persistent directory section
internal class DirectorySection(private val view: View) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    // Single section count
    override fun getItemCount() = 1

    // Section view reuse
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = object : RecyclerView.ViewHolder(view) {}

    // Static section content
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
}

internal class CenterAdapter(
    private val openClinic: (String) -> Unit,
    private val call: (String) -> Unit,
    private val showPin: (String) -> Unit,
) :
    ListAdapter<CenterRow, CenterAdapter.Holder>(Diff) {

    internal class Holder(val binding: ItemCenterBinding) : RecyclerView.ViewHolder(binding.root)

    // Clinic card creation
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemCenterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        ViewCompat.setAccessibilityHeading(binding.clinicName, true)
        binding.clinicArea.smallIcon(R.drawable.ic_rabi_map_pin)
        binding.clinicHours.smallIcon(R.drawable.ic_rabi_clock)
        val config = parent.resources.configuration
        if (config.screenWidthDp / config.fontScale < 354) binding.clinicActions.stackButtons()
        return Holder(binding)
    }

    // Clinic card content
    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val row = getItem(position)
        val center = row.center
        val status = row.status
        val context = root.context
        val locale = root.resources.configuration.locales[0]
        val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .withZone(Center.MANILA)
        clinicName.text = center.name
        clinicArea.text = center.town.name
        clinicType.text = context.clinicType(center)
        val hoursLabel = when (status.open) {
            true -> R.string.center_open
            false -> R.string.center_closed
            null -> R.string.center_hours_unknown
        }
        clinicHours.setText(hoursLabel)
        val listed = center.listing?.hoursText != null && !row.stale
        if (center.listing != null) clinicHours.setText(R.string.clinic_no_hours)
        clinicHours.isVisible = !listed
        val report = status.report
        clinicVaccine.showStock(report?.status, center.phone != null)
        clinicReport.isVisible = report != null
        clinicReport.text = if (report == null) {
            null
        } else {
            val reportDate = date.format(report.reportedAt)
            context.getString(R.string.center_report, reportDate)
        }

        clinicAddress.text = center.address.removeSuffix(", Pangasinan").removeSuffix(", " + center.town.name)
            .ifBlank { context.getString(R.string.address_unknown) }
        clinicSchedule.isVisible = listed
        if (listed) clinicSchedule.text = context.scheduleLabel(center)
        val pinned = !row.stale && center.point != null
        clinicPin.setText(if (pinned) R.string.detail_directions else R.string.clinic_no_pin)
        clinicPin.isEnabled = !row.stale
        clinicCall.isEnabled = !row.stale
        clinicCall.setText(if (center.phone != null) R.string.pin_call else R.string.clinic_no_call)
        clinicCall.setOnClickListener { call(center.id) }
        clinicPin.setOnClickListener { showPin(center.id) }
        for (button in listOf(clinicCall, clinicPin)) {
            button.contentDescription = context.getString(R.string.center_area, button.text, center.name)
        }
        clinicDistance.isVisible = row.meters != null
        clinicDistance.text = context.distanceLabel(row, if (row.nearest) center.id else null)
        root.setOnClickListener {
            if (!pinned) openClinic(center.id) else showPin(center.id)
        }
        centerView.contentDescription = context.getString(R.string.center_area, centerView.text, center.name)
        centerView.setOnClickListener { openClinic(center.id) }
    }

    private object Diff : DiffUtil.ItemCallback<CenterRow>() {
        // Clinic identity comparison
        override fun areItemsTheSame(oldItem: CenterRow, newItem: CenterRow) = oldItem.center.id == newItem.center.id

        // Clinic content comparison
        override fun areContentsTheSame(oldItem: CenterRow, newItem: CenterRow) = oldItem == newItem
    }
}
