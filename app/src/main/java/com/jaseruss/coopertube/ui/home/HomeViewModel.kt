package com.jaseruss.coopertube.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jaseruss.coopertube.CooperTubeApp
import com.jaseruss.coopertube.data.local.PlayableChannel
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.data.repository.SyncManager
import com.jaseruss.coopertube.data.repository.SyncStatus
import com.jaseruss.coopertube.data.repository.WhitelistRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class HomeState(
    val channels: List<PlayableChannel>,
    /** Null means the latest videos from every channel. */
    val selected: PlayableChannel?,
    val videos: List<PlayableVideo>,
    /** Only known for a single channel. */
    val videoCount: Int?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: WhitelistRepository,
    private val syncManager: SyncManager,
) : ViewModel() {

    /** Older videos are read from the database only as the list is scrolled down to them. */
    private data class Request(val channelId: String?, val limit: Int = PAGE_SIZE)

    private val request = MutableStateFlow(Request(channelId = null))

    val syncStatus: StateFlow<SyncStatus> = syncManager.status

    /** Null until the database has been read. */
    val state: StateFlow<HomeState?> = combine(repository.channels, request) { channels, request ->
        // A channel that has just been taken off the whitelist falls back to the latest videos
        Triple(channels, channels.find { it.channelId == request.channelId }, request.limit)
    }.flatMapLatest { (channels, selected, limit) ->
        combine(videos(selected, limit), count(selected)) { videos, count ->
            HomeState(channels, selected, videos, count)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        syncManager.sync()
    }

    fun select(channelId: String?) {
        request.value = Request(channelId)
    }

    fun refresh() = syncManager.sync()

    /** Called when the end of the list comes into view. [shown] is how many videos it has now. */
    fun loadMore(shown: Int) = request.update {
        if (shown >= it.limit) it.copy(limit = shown + PAGE_SIZE) else it
    }

    private fun videos(channel: PlayableChannel?, limit: Int): Flow<List<PlayableVideo>> =
        if (channel == null) repository.latestVideos(limit) else repository.channelVideos(channel.channelId, limit)

    private fun count(channel: PlayableChannel?): Flow<Int?> =
        if (channel == null) flowOf(null) else repository.channelVideoCount(channel.channelId).map { it }

    companion object {
        private const val PAGE_SIZE = 60

        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as CooperTubeApp).container
                HomeViewModel(container.whitelistRepository, container.syncManager)
            }
        }
    }
}
