package com.jaseruss.coopertube.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jaseruss.coopertube.CooperTubeApp
import com.jaseruss.coopertube.data.repository.WhitelistCounts
import com.jaseruss.coopertube.data.repository.WhitelistRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(repository: WhitelistRepository) : ViewModel() {

    /** Null until the database has been read. */
    val counts: StateFlow<WhitelistCounts?> =
        repository.counts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as CooperTubeApp
                HomeViewModel(app.container.whitelistRepository)
            }
        }
    }
}
