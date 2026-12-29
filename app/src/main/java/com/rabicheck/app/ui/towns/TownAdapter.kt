package com.rabicheck.app.ui.towns

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import androidx.core.view.isVisible
import com.rabicheck.app.R
import com.rabicheck.app.data.model.Town
import com.rabicheck.app.databinding.ItemTownBinding

internal class TownAdapter : BaseAdapter() {
    private var items = emptyList<Town>()
    private var searching = false

    // Update town list
    fun submit(towns: List<Town>, search: Boolean) {
        items = towns
        searching = search
        notifyDataSetChanged()
    }

    // Count town options
    override fun getCount(): Int {
        val extraRow = if (searching) 0 else 1
        return items.size + extraRow
    }

    // Get town by position
    override fun getItem(position: Int): Town? =
        if (searching) items[position] else items.getOrNull(position - 1)

    // Identify town row
    override fun getItemId(position: Int) = position.toLong()

    // Display town option
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val existing = convertView?.tag as? ItemTownBinding
        val binding = if (existing == null) {
            val inflater = LayoutInflater.from(parent.context)
            ItemTownBinding.inflate(inflater, parent, false)
        } else {
            existing
        }
        val town = getItem(position)
        with(binding) {
            root.tag = this
            if (town == null) {
                row.setBackgroundResource(R.drawable.bg_town_all)
                icon.setImageResource(R.drawable.ic_rabi_map)
                name.text = parent.context.getString(R.string.town_all)
            } else {
                row.setBackgroundResource(0)
                icon.setImageResource(R.drawable.ic_rabi_map_pin)
                name.text = town.name
            }
            divider.isVisible = town != null && !searching
        }
        return binding.root
    }
}
