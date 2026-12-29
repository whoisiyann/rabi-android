package com.rabicheck.app.data.remote

import com.rabicheck.app.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import java.io.IOException

// Set up Supabase when first needed
internal val publicClient by lazy {
    val projectUrl = BuildConfig.SUPABASE_URL
    val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    if (projectUrl.isEmpty() || publishableKey.isEmpty()) {
        throw IOException("Supabase is not configured")
    }

    createSupabaseClient(projectUrl, publishableKey) {
        defaultLogLevel = LogLevel.NONE
        install(Postgrest)
    }
}
