package com.rabicheck.app.data.remote

import com.rabicheck.app.BuildConfig
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import java.io.IOException

internal val publicClient by lazy {
    if (BuildConfig.SUPABASE_URL.isEmpty() || BuildConfig.SUPABASE_PUBLISHABLE_KEY.isEmpty()) {
        throw IOException("Supabase is not configured")
    }
    createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) {
        defaultLogLevel = LogLevel.NONE
        install(Postgrest)
    }
}
