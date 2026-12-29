package com.rabicheck.app.data.repository

import android.content.Context
import androidx.core.content.edit

class OnboardingPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("onboarding", Context.MODE_PRIVATE)

    var completed: Boolean
        // Check setup status
        get() = preferences.getBoolean("completed", false)

        // Save setup status
        set(value) = preferences.edit { putBoolean("completed", value) }
}
