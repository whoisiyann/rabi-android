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

// Keep the search field and its input connection intact while the rows change.
internal class DirectorySection(private val view: View) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    override fun getItemCount() = 1
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = object : RecyclerView.ViewHolder(view) {}
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = Unit
}

internal class CenterAdapter(private val select: (String) -> Unit) :
    ListAdapter<CenterRow, CenterAdapter.Holder>(Diff) {

    internal class Holder(val binding: ItemCenterBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemCenterBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        ViewCompat.setAccessibilityHeading(binding.clinicName, true)
        return Holder(binding)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) = with(holder.binding) {
        val (center, status, expanded) = getItem(position)
        val context = root.context
        val locale = root.resources.configuration.locales[0]
        val date = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale).withZone(Center.MANILA)
        clinicName.text = center.name
        clinicArea.text = context.getString(R.string.center_area, center.town.name, center.type.name)
        clinicHours.setText(when (status.open) {
            true -> R.string.center_open
            false -> R.string.center_closed
            null -> R.string.center_hours_unknown
        })
        clinicVaccine.setText(when (status.report?.status) {
            VaccineStatus.AVAILABLE -> R.string.center_vaccine_available
            VaccineStatus.LIMITED -> R.string.center_vaccine_limited
            VaccineStatus.OUT_OF_STOCK -> R.string.center_vaccine_out
            else -> R.string.center_vaccine_unknown
        })
        clinicReport.isVisible = status.report != null
        clinicReport.text = status.report?.let { context.getString(R.string.center_report, date.format(it.reportedAt)) }
        clinicAddress.isVisible = expanded
        clinicAddress.text = center.address
        clinicVerified.isVisible = expanded
        clinicVerified.text = context.getString(R.string.center_verified, date.format(center.verifiedAt))
        centerView.setText(if (expanded) R.string.center_hide else R.string.center_view)
        centerView.contentDescription = context.getString(R.string.center_area, centerView.text, center.name)
        centerView.setOnClickListener { select(center.id) }
    }

    private object Diff : DiffUtil.ItemCallback<CenterRow>() {
        override fun areItemsTheSame(oldItem: CenterRow, newItem: CenterRow) = oldItem.center.id == newItem.center.id
        override fun areContentsTheSame(oldItem: CenterRow, newItem: CenterRow) = oldItem == newItem
    }
}
