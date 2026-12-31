package com.rabicheck.app.ui.centers

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.navGraphViewModels
import com.rabicheck.app.R
import com.rabicheck.app.data.model.CenterType
import com.rabicheck.app.databinding.DialogMapSheetBinding
import com.rabicheck.app.databinding.ItemMappedTownBinding
import com.rabicheck.app.viewmodel.centers.CenterListState
import com.rabicheck.app.viewmodel.centers.CenterListViewModel
import java.text.NumberFormat
import kotlinx.coroutines.launch

internal enum class MapSheet { TOWNS, FILTERS, STEPS, NEAREST }

class MapSheetDialog : DialogFragment(R.layout.dialog_map_sheet) {
    private val model by navGraphViewModels<CenterListViewModel>(R.id.onboarding)
    private val page get() = MapSheet.valueOf(requireNotNull(requireArguments().getString("page")))

    override fun getTheme() = R.style.Theme_Rabi_LocationOverlay

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val binding = DialogMapSheetBinding.bind(view)
        binding.mapSheet.revealClinic()
        binding.root.setOnClickListener { dismiss() }
        binding.sheetHeading.close.setOnClickListener { dismiss() }
        ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.updatePadding(top = maxOf(view.height / 9, bars.top), left = bars.left, right = bars.right)
            binding.mapSheet.updatePadding(bottom = bars.bottom + dp(14))
            insets
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { binding.render(it) }
            }
        }
    }

    private fun dp(amount: Int) = (amount * resources.displayMetrics.density).toInt()

    private fun DialogMapSheetBinding.render(state: CenterListState) {
        val title = sheetHeading.title
        title.textSize = 20f
        choices.removeAllViews()
        when (page) {
            MapSheet.TOWNS -> {
                title.setText(R.string.clinic_map_area)
                val towns = state.mappedTowns
                val total = towns.values.sum()
                sheetIntro.text = getString(R.string.center_area,
                    resources.getQuantityString(R.plurals.clinic_count, total, total),
                    resources.getQuantityString(R.plurals.clinic_area_count, towns.size, towns.size))
                val numbers = NumberFormat.getIntegerInstance(resources.configuration.locales[0])
                for ((town, count) in towns.entries.sortedBy { it.key.name }) {
                    val row = ItemMappedTownBinding.inflate(layoutInflater, choices, false)
                    row.areaName.text = town.name
                    row.areaCount.text = numbers.format(count)
                    val countLabel = resources.getQuantityString(R.plurals.clinic_count, count, count)
                    row.root.contentDescription = getString(R.string.center_area, town.name, countLabel)
                    row.root.isSelected = town == state.town
                    row.root.setOnClickListener {
                        model.browseTown(town)
                        dismiss()
                    }
                    choices.addView(row.root)
                }
                choice(getString(R.string.center_all)) { model.browseTown(null); dismiss() }
            }
            MapSheet.FILTERS -> {
                title.setText(R.string.clinic_map_filters)
                sheetIntro.text = state.town?.name ?: getString(R.string.center_all)
                filter(R.string.all_day_filter, state.allDay, model::toggleAllDay)
                filter(R.string.center_open, state.openOnly) {
                    dismiss()
                    (requireParentFragment() as CenterListFragment).toggleOpen()
                }
                filter(R.string.center_abtc, state.type == CenterType.ABTC) { model.toggleType(CenterType.ABTC) }
                filter(R.string.center_rhu, state.type == CenterType.RHU) { model.toggleType(CenterType.RHU) }
                choice(getString(R.string.center_clear)) { model.clear(); dismiss() }
            }
            MapSheet.STEPS -> {
                val road = state.trip.road ?: return dismiss()
                title.setText(R.string.clinic_steps_title)
                sheetIntro.text = state.trip.destination?.name
                road.steps.forEachIndexed { index, step ->
                    choice(getString(R.string.center_area, (index + 1).toString(), requireContext().instruction(step)))
                }
                choice(getString(R.string.route_credit))
            }
            MapSheet.NEAREST -> {
                title.setText(R.string.clinic_map_locate)
                sheetIntro.setText(R.string.clinic_map_permission)
                choice(getString(R.string.clinic_allow), R.drawable.ic_rabi_crosshair, true) {
                    model.findAlternatives()
                    dismiss()
                }
                choice(getString(android.R.string.cancel)) { dismiss() }
            }
        }
    }

    private fun DialogMapSheetBinding.filter(label: Int, checked: Boolean, toggle: () -> Unit) {
        choice(getString(label), if (checked) R.drawable.ic_rabi_check else null, checked, toggle)
    }

    private fun DialogMapSheetBinding.choice(
        label: String, icon: Int? = null, selected: Boolean = false, action: (() -> Unit)? = null,
    ) {
        val item = TextView(requireContext())
        item.setTextAppearance(R.style.Widget_Rabi_OnboardingText_Strong)
        item.text = label
        item.gravity = android.view.Gravity.CENTER_VERTICAL
        item.minimumHeight = dp(58)
        item.setPadding(dp(14), dp(10), dp(14), dp(10))
        item.setTextColor(requireContext().getColor(if (selected) R.color.rabi_surface else R.color.rabi_ink))
        item.setBackgroundResource(R.drawable.bg_icon_tile)
        val fill = if (selected) R.color.rabi_brown else R.color.rabi_panel
        item.backgroundTintList = android.content.res.ColorStateList.valueOf(requireContext().getColor(fill))
        item.compoundDrawablePadding = dp(10)
        if (icon != null) item.smallIcon(icon)
        item.isSelected = selected
        if (action != null) {
            item.isFocusable = true
            item.setOnClickListener { action() }
        }
        val params = android.widget.LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(6)
        choices.addView(item, params)
    }

    companion object {
        internal fun create(page: MapSheet) = MapSheetDialog().apply {
            arguments = Bundle().apply { putString("page", page.name) }
        }
    }
}
