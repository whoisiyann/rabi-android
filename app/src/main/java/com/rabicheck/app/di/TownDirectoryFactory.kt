package com.rabicheck.app.di

import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rabicheck.app.data.remote.SupabaseTownSource
import com.rabicheck.app.data.repository.RemoteTownRepository
import com.rabicheck.app.data.repository.TownRepository
import com.rabicheck.app.viewmodel.towns.TownDirectoryViewModel

fun townDirectoryFactory(
    repository: TownRepository = RemoteTownRepository(SupabaseTownSource::fetch),
) = viewModelFactory {
    initializer { TownDirectoryViewModel(repository) }
}
