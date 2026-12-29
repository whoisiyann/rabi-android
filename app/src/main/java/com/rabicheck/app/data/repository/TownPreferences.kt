package com.rabicheck.app.data.repository

import android.content.Context
import androidx.core.content.edit
import com.rabicheck.app.data.model.Town

internal class TownPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("town_selection", Context.MODE_PRIVATE)

    var selected: Town?
        // Read saved town
        get() {
            val townId = preferences.getString("id", null) ?: return null
            val townName = preferences.getString("name", null) ?: return null
            return Town(townId, townName)
        }

        // Update saved town
        set(value) {
            preferences.edit {
                putString("id", value?.id)
                putString("name", value?.name)
            }
        }
}
