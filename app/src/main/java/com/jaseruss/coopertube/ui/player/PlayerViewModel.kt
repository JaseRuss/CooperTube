package com.jaseruss.coopertube.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jaseruss.coopertube.CooperTubeApp
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.data.remote.YouTubeMetadataProvider
import com.jaseruss.coopertube.data.repository.WhitelistRepository
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface PlayerPage {
    data object Checking : PlayerPage
    data object Blocked : PlayerPage

    /** [more] starts with the video that comes next. */
    data class Allowed(
        val video: PlayableVideo?,
        val more: List<PlayableVideo>,
        val usePlayerGuard: Boolean,
    ) : PlayerPage
}

/** [isFromFavourites] makes the other favourites come next, instead of videos from the same channel. */
class PlayerViewModel(
    private val videoId: String,
    isFromFavourites: Boolean,
    private val repository: WhitelistRepository,
    metadata: YouTubeMetadataProvider,
    settings: SettingsDataStore,
) : ViewModel() {
    private val _page = MutableStateFlow<PlayerPage>(PlayerPage.Checking)
    val page: StateFlow<PlayerPage> = _page.asStateFlow()

    val isFavourite: StateFlow<Boolean> = repository.favouriteIds.map { videoId in it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _isShort = MutableStateFlow<Boolean?>(null)

    /** Null until YouTube has said. The video doesn't wait for it. */
    val isShort: StateFlow<Boolean?> = _isShort.asStateFlow()

    init {
        viewModelScope.launch {
            _isShort.value = try {
                metadata.isShort(videoId)
            } catch (_: IOException) {
                null
            }
        }
        viewModelScope.launch {
            // The gate: the player is only created once this has said yes
            _page.value = if (!repository.isVideoAllowed(videoId)) {
                PlayerPage.Blocked
            } else {
                val video = repository.playableVideo(videoId)
                val channelId = video?.channelId
                val list = when {
                    isFromFavourites -> repository.favouriteVideos(limit = MAX_LIST)
                    channelId != null -> repository.channelVideos(channelId, limit = MAX_LIST)
                    else -> repository.latestVideos(limit = MAX_LIST)
                }
                PlayerPage.Allowed(video, moreAfter(videoId, list.first()), settings.settings.first().usePlayerGuard)
            }
        }
    }

    fun setFavourite(isFavourite: Boolean) {
        viewModelScope.launch { repository.setFavourite(videoId, isFavourite) }
    }

    /** Called once the video plays, so one that YouTube refuses to play doesn't count as watched. */
    fun onWatched() {
        viewModelScope.launch { repository.addRecent(videoId) }
    }

    companion object {
        private const val MAX_LIST = 2_000
        private const val MAX_MORE = 50

        /** The videos that follow this one, wrapping round to the newest at the end of the list. */
        fun moreAfter(videoId: String, videos: List<PlayableVideo>): List<PlayableVideo> {
            val index = videos.indexOfFirst { it.videoId == videoId }
            return (videos.drop(index + 1) + videos.take(index.coerceAtLeast(0))).take(MAX_MORE)
        }

        fun factory(videoId: String, isFromFavourites: Boolean) = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as CooperTubeApp).container
                PlayerViewModel(
                    videoId, isFromFavourites, container.whitelistRepository, container.metadata, container.settings,
                )
            }
        }
    }
}
