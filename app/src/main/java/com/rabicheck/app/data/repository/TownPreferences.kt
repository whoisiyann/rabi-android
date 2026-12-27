package com.rabicheck.app.data.repository

import android.content.Context
import androidx.core.content.edit
import com.rabicheck.app.data.model.Town

internal class TownPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("town_selection", Context.MODE_PRIVATE)

    var selected: Town?
        get() {
            val id = preferences.getString("id", null) ?: return null
            val name = preferences.getString("name", null) ?: return null
            return Town(id, name)
        }
        set(value) {
            preferences.edit {
                putString("id", value?.id)
                putString("name", value?.name)
            }
        }
}
