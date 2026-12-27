package com.rabicheck.app.di

import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rabicheck.app.data.remote.SupabaseTownSource
import com.rabicheck.app.data.repository.RemoteTownRepository
import com.rabicheck.app.data.repository.TownRepository
import com.rabicheck.app.viewmodel.towns.TownDirectoryViewModel

internal fun townRepository(): TownRepository = RemoteTownRepository(SupabaseTownSource::fetch)

fun townDirectoryFactory(repository: TownRepository = townRepository()) = viewModelFactory {
    initializer { TownDirectoryViewModel(repository) }
}
