package com.rabicheck.app.di

import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rabicheck.app.data.repository.TownRepository
import com.rabicheck.app.viewmodel.towns.TownDirectoryViewModel

fun townDirectoryFactory(repository: TownRepository) = viewModelFactory {
    initializer { TownDirectoryViewModel(repository) }
}
