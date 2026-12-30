package com.jaseruss.coopertube.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jaseruss.coopertube.CooperTubeApp
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.data.repository.WhitelistRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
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

class PlayerViewModel(
    videoId: String,
    repository: WhitelistRepository,
    settings: SettingsDataStore,
) : ViewModel() {
    private val _page = MutableStateFlow<PlayerPage>(PlayerPage.Checking)
    val page: StateFlow<PlayerPage> = _page.asStateFlow()

    init {
        viewModelScope.launch {
            // The gate: the player is only created once this has said yes
            _page.value = if (!repository.isVideoAllowed(videoId)) {
                PlayerPage.Blocked
            } else {
                val video = repository.playableVideo(videoId)
                val list = video?.channelId
                    ?.let { repository.channelVideos(it, limit = MAX_LIST) }
                    ?: repository.latestVideos(limit = MAX_LIST)
                PlayerPage.Allowed(video, moreAfter(videoId, list.first()), settings.settings.first().usePlayerGuard)
            }
        }
    }

    companion object {
        private const val MAX_LIST = 2_000
        private const val MAX_MORE = 50

        /** The videos that follow this one, wrapping round to the newest at the end of the list. */
        fun moreAfter(videoId: String, videos: List<PlayableVideo>): List<PlayableVideo> {
            val index = videos.indexOfFirst { it.videoId == videoId }
            return (videos.drop(index + 1) + videos.take(index.coerceAtLeast(0))).take(MAX_MORE)
        }

        fun factory(videoId: String) = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as CooperTubeApp).container
                PlayerViewModel(videoId, container.whitelistRepository, container.settings)
            }
        }
    }
}
