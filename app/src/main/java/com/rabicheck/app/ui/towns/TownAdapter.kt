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

    fun submit(towns: List<Town>, search: Boolean) {
        items = towns
        searching = search
        notifyDataSetChanged()
    }

    override fun getCount() = items.size + if (searching) 0 else 1

    override fun getItem(position: Int): Town? =
        if (searching) items[position] else items.getOrNull(position - 1)

    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val binding = convertView?.tag as? ItemTownBinding
            ?: ItemTownBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        val town = getItem(position)
        with(binding) {
            root.tag = this
            row.setBackgroundResource(if (town == null) R.drawable.bg_town_all else 0)
            icon.setImageResource(if (town == null) R.drawable.ic_rabi_map else R.drawable.ic_rabi_map_pin)
            name.text = town?.name ?: parent.context.getString(R.string.town_all)
            divider.isVisible = town != null && !searching
        }
        return binding.root
    }
}
