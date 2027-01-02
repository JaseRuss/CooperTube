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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HomeSection {
    /** The newest videos from every channel. */
    data object Latest : HomeSection
    data object Recents : HomeSection
    data object Favourites : HomeSection
    data class Channel(val channel: PlayableChannel) : HomeSection
}

data class HomeState(
    val channels: List<PlayableChannel>,
    val section: HomeSection,
    val videos: List<PlayableVideo>,
    val favouriteIds: Set<String>,
    /** Only known for a single channel. */
    val videoCount: Int?,
    val idsHiddenFromLatest: Set<String>,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val repository: WhitelistRepository,
    private val syncManager: SyncManager,
) : ViewModel() {

    /** Older videos are read from the database only as the list is scrolled down to them. */
    private data class Request(val section: HomeSection, val limit: Int = PAGE_SIZE)

    private val request = MutableStateFlow(Request(HomeSection.Latest))

    val syncStatus: StateFlow<SyncStatus> = syncManager.status

    /** Null until the database has been read. */
    val state: StateFlow<HomeState?> = combine(repository.channels, request) { channels, request ->
        Triple(channels, current(request.section, channels), request.limit)
    }.flatMapLatest { (channels, section, limit) ->
        combine(
            videos(section, limit), count(section), repository.favouriteIds, repository.idsHiddenFromLatest,
        ) { videos, count, favouriteIds, hiddenIds ->
            HomeState(channels, section, videos, favouriteIds, count, hiddenIds)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        syncManager.sync()
    }

    fun select(section: HomeSection) {
        request.value = Request(section)
    }

    fun setFavourite(videoId: String, isFavourite: Boolean) {
        viewModelScope.launch { repository.setFavourite(videoId, isFavourite) }
    }

    fun setShownInLatest(channelId: String, isShown: Boolean) {
        viewModelScope.launch { repository.setShownInLatest(channelId, isShown) }
    }

    fun refresh() = syncManager.sync()

    /** Called when the end of the list comes into view. [shown] is how many videos it has now. */
    fun loadMore(shown: Int) = request.update {
        if (shown >= it.limit) it.copy(limit = shown + PAGE_SIZE) else it
    }

    /** A channel that has just been taken off the whitelist falls back to the latest videos. */
    private fun current(section: HomeSection, channels: List<PlayableChannel>): HomeSection {
        if (section !is HomeSection.Channel) return section
        val channel = channels.find { it.channelId == section.channel.channelId } ?: return HomeSection.Latest
        return HomeSection.Channel(channel)
    }

    private fun videos(section: HomeSection, limit: Int): Flow<List<PlayableVideo>> = when (section) {
        HomeSection.Latest -> repository.latestVideos(limit)
        HomeSection.Recents -> repository.recentVideos
        HomeSection.Favourites -> repository.favouriteVideos(limit)
        is HomeSection.Channel -> repository.channelVideos(section.channel.channelId, limit)
    }

    private fun count(section: HomeSection): Flow<Int?> =
        if (section is HomeSection.Channel) repository.channelVideoCount(section.channel.channelId) else flowOf(null)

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
