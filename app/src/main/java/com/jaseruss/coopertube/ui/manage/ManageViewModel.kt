package com.jaseruss.coopertube.ui.manage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.jaseruss.coopertube.CooperTubeApp
import com.jaseruss.coopertube.data.local.AppSettings
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.data.remote.ChannelInfo
import com.jaseruss.coopertube.data.remote.VideoInfo
import com.jaseruss.coopertube.data.remote.YouTubeMetadataProvider
import com.jaseruss.coopertube.data.repository.SyncManager
import com.jaseruss.coopertube.data.repository.SyncStatus
import com.jaseruss.coopertube.data.repository.WhitelistRepository
import com.jaseruss.coopertube.data.repository.WhitelistRow
import com.jaseruss.coopertube.data.security.PinGate
import com.jaseruss.coopertube.data.update.AppUpdater
import com.jaseruss.coopertube.util.YouTubeLink
import com.jaseruss.coopertube.util.YouTubeUrlParser
import java.io.IOException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ManageState(
    val channels: List<WhitelistRow>,
    val videos: List<WhitelistRow>,
    val settings: AppSettings,
)

sealed interface AddState {
    data object Idle : AddState
    data object LookingUp : AddState
    enum class Problem : AddState { NOT_A_LINK, NOT_FOUND, OFFLINE }
    data class FoundChannel(val channel: ChannelInfo) : AddState
    data class FoundVideo(val videoId: String, val video: VideoInfo) : AddState
}

class ManageViewModel(
    private val repository: WhitelistRepository,
    private val settings: SettingsDataStore,
    private val metadata: YouTubeMetadataProvider,
    private val syncManager: SyncManager,
    private val pinGate: PinGate,
    val updater: AppUpdater,
) : ViewModel() {

    val state: StateFlow<ManageState?> =
        combine(repository.channelRows, repository.videoRows, settings.settings, ::ManageState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val syncStatus: StateFlow<SyncStatus> = syncManager.status

    private val _addState = MutableStateFlow<AddState>(AddState.Idle)
    val addState: StateFlow<AddState> = _addState.asStateFlow()
    private var lookUp: Job? = null

    /** Finds what a link points to, so an adult can check it before it is added. */
    fun lookUp(input: String) {
        lookUp?.cancel()
        lookUp = viewModelScope.launch {
            _addState.value = AddState.LookingUp
            _addState.value = try {
                when (val link = YouTubeUrlParser.parse(input)) {
                    null -> AddState.Problem.NOT_A_LINK
                    is YouTubeLink.Video ->
                        metadata.getVideo(link.videoId)?.let { AddState.FoundVideo(link.videoId, it) }
                    is YouTubeLink.Channel -> metadata.getChannel(link.channelId)?.let(AddState::FoundChannel)
                    is YouTubeLink.Handle -> metadata.getChannelByHandle(link.handle)?.let(AddState::FoundChannel)
                } ?: AddState.Problem.NOT_FOUND
            } catch (_: IOException) {
                AddState.Problem.OFFLINE
            }
        }
    }

    fun confirmAdd() {
        val found = _addState.value
        _addState.value = AddState.Idle
        viewModelScope.launch {
            when (found) {
                is AddState.FoundChannel -> {
                    repository.addChannel(found.channel)
                    syncManager.sync()
                }
                is AddState.FoundVideo -> repository.addVideo(found.videoId, found.video)
                else -> Unit
            }
        }
    }

    fun clearAdd() {
        lookUp?.cancel()
        _addState.value = AddState.Idle
    }

    fun setChannelEnabled(channelId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setChannelEnabled(channelId, enabled)
            if (enabled) syncManager.sync()
        }
    }

    fun removeChannel(channelId: String) {
        viewModelScope.launch { repository.removeChannel(channelId) }
    }

    fun setVideoEnabled(videoId: String, enabled: Boolean) {
        viewModelScope.launch { repository.setVideoEnabled(videoId, enabled) }
    }

    fun removeVideo(videoId: String) {
        viewModelScope.launch { repository.removeVideo(videoId) }
    }

    fun saveGitHubUrl(url: String) {
        viewModelScope.launch {
            settings.setGithubWhitelistUrl(url)
            syncManager.sync()
        }
    }

    fun sync() = syncManager.sync()

    fun setPlayerGuard(enabled: Boolean) {
        viewModelScope.launch { settings.setPlayerGuard(enabled) }
    }

    fun changePin(pin: String) {
        viewModelScope.launch { pinGate.setPin(pin) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as CooperTubeApp).container
                with(container) {
                    ManageViewModel(whitelistRepository, settings, metadata, syncManager, pinGate, updater)
                }
            }
        }
    }
}
