package com.jaseruss.coopertube.data.repository

import com.jaseruss.coopertube.data.local.GitHubWhitelistDao
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.data.local.VideoDao
import com.jaseruss.coopertube.data.local.VideoSource
import com.jaseruss.coopertube.data.local.WhitelistedVideo
import com.jaseruss.coopertube.data.remote.GitHubWhitelistSource
import com.jaseruss.coopertube.data.remote.WhitelistFormatException
import com.jaseruss.coopertube.data.remote.YouTubeMetadataProvider
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SyncStatus(
    /** What is being fetched right now, or null when idle. */
    val activity: String? = null,
    val gitHubError: String? = null,
    val channelErrors: List<String> = emptyList(),
)

/**
 * Keeps the GitHub list and every whitelisted channel up to date, one run at a time. The list is checked on
 * every run, but a channel is left alone for 24 hours after it has synced.
 */
class SyncManager(
    scope: CoroutineScope,
    private val settings: SettingsDataStore,
    private val gitHubSource: GitHubWhitelistSource,
    private val gitHubWhitelistDao: GitHubWhitelistDao,
    private val videoDao: VideoDao,
    private val metadata: YouTubeMetadataProvider,
    private val repository: WhitelistRepository,
    private val channelSyncer: ChannelSyncer,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val requests = Channel<Unit>(Channel.CONFLATED)
    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    init {
        scope.launch { for (request in requests) run() }
    }

    /** Asks for a sync. If one is already running, another follows it, so nothing just added is missed. */
    fun sync() {
        requests.trySend(Unit)
    }

    private suspend fun run() {
        try {
            _status.value = SyncStatus(activity = "Checking the whitelist")
            val gitHubError = syncGitHub()
            _status.update { it.copy(gitHubError = gitHubError) }

            val channels = repository.channels.first().filter { channelSyncer.isDue(it.channelId) }
            // Every channel gets its latest videos before any of the slower full pulls start
            val needsPull = channels.filter { channel ->
                _status.update { it.copy(activity = "Checking ${channel.title} for new videos") }
                attempt(channel.title) { channelSyncer.refresh(channel.channelId) } ?: false
            }
            needsPull.forEach { channel ->
                _status.update { it.copy(activity = "Getting all videos from ${channel.title}") }
                attempt(channel.title) {
                    channelSyncer.pullAll(channel.channelId) { done, total ->
                        _status.update { it.copy(activity = "Getting all videos from ${channel.title}: $done of $total") }
                    }
                }
            }
        } finally {
            _status.update { it.copy(activity = null) }
        }
    }

    /** Returns what went wrong, if anything. The last good copy of the list stays in use. */
    private suspend fun syncGitHub(): String? {
        val url = settings.settings.first().githubWhitelistUrl
        if (url == null) {
            gitHubWhitelistDao.replaceAll(emptyList())
            return null
        }
        return try {
            gitHubWhitelistDao.replaceAll(gitHubSource.fetch(url))
            settings.setGithubLastSyncedAt(now())
            saveGitHubVideos()
            null
        } catch (e: IOException) {
            "Couldn't load the GitHub list: ${e.message}"
        } catch (e: WhitelistFormatException) {
            e.message
        } catch (e: IllegalArgumentException) {
            "The GitHub list address isn't a valid link"
        }
    }

    /** Videos listed one at a time need a row of their own, or there would be nothing to show. */
    private suspend fun saveGitHubVideos() {
        val rows = gitHubWhitelistDao.getVideos().mapNotNull { entry ->
            if (videoDao.getVideo(entry.youtubeId) != null) return@mapNotNull null
            val info = metadata.getVideo(entry.youtubeId)
            WhitelistedVideo(
                videoId = entry.youtubeId,
                channelId = null,
                title = info?.title ?: entry.title,
                channelTitle = info?.channelTitle,
                publishedAt = null,
                channelOrder = null,
                addedAt = now(),
                source = VideoSource.CHANNEL_SYNC,
            )
        }
        videoDao.insertSynced(rows)
    }

    private suspend fun <T> attempt(channelTitle: String, block: suspend () -> T): T? = try {
        block()
    } catch (e: IOException) {
        _status.update { it.copy(channelErrors = it.channelErrors + "$channelTitle: ${e.message}") }
        null
    }
}
