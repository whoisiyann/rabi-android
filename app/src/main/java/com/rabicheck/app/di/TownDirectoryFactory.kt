package com.rabicheck.app.di

import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rabicheck.app.data.remote.SupabaseTownSource
import com.rabicheck.app.data.repository.RemoteTownRepository
import com.rabicheck.app.data.repository.TownRepository
import com.rabicheck.app.viewmodel.towns.TownDirectoryViewModel

// Create town repository
internal fun townRepository(): TownRepository {
    return RemoteTownRepository(fetch = SupabaseTownSource::fetch)
}

// Create town directory factory
fun townDirectoryFactory(
    repository: TownRepository = townRepository(),
) = viewModelFactory {
    initializer {
        TownDirectoryViewModel(repository)
    }
}
