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
import com.rabicheck.app.data.model.VaccineStatus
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

internal class CenterAdapter(private val openClinic: (String) -> Unit) :
    ListAdapter<CenterRow, CenterAdapter.Holder>(Diff) {

    internal class Holder(val binding: ItemCenterBinding) : RecyclerView.ViewHolder(binding.root)

    // Clinic card creation
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemCenterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        ViewCompat.setAccessibilityHeading(binding.clinicName, true)
        return Holder(binding)
    }

    // Clinic card content
    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val (center, status, expanded) = getItem(position)
        val context = root.context
        val locale = root.resources.configuration.locales[0]
        val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .withZone(Center.MANILA)
        clinicName.text = center.name
        clinicArea.text = context.getString(R.string.center_area, center.town.name, center.type.name)
        val hoursLabel = when (status.open) {
            true -> R.string.center_open
            false -> R.string.center_closed
            null -> R.string.center_hours_unknown
        }
        clinicHours.setText(hoursLabel)

        val report = status.report
        val vaccineLabel = when (report?.status) {
            VaccineStatus.AVAILABLE -> R.string.center_vaccine_available
            VaccineStatus.LIMITED -> R.string.center_vaccine_limited
            VaccineStatus.OUT_OF_STOCK -> R.string.center_vaccine_out
            else -> R.string.center_vaccine_unknown
        }
        clinicVaccine.setText(vaccineLabel)
        clinicReport.isVisible = report != null
        clinicReport.text = if (report == null) {
            null
        } else {
            val reportDate = date.format(report.reportedAt)
            context.getString(R.string.center_report, reportDate)
        }

        clinicAddress.isVisible = expanded
        clinicAddress.text = center.address
        clinicVerified.isVisible = expanded
        clinicVerified.text = context.getString(R.string.center_verified, date.format(center.verifiedAt))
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
