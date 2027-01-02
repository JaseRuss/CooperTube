package com.jaseruss.coopertube.data.repository

import com.jaseruss.coopertube.data.local.ChannelDao
import com.jaseruss.coopertube.data.local.ChannelHiddenFromLatest
import com.jaseruss.coopertube.data.local.FavouriteDao
import com.jaseruss.coopertube.data.local.FavouriteVideo
import com.jaseruss.coopertube.data.local.GitHubWhitelistDao
import com.jaseruss.coopertube.data.local.GitHubWhitelistEntry
import com.jaseruss.coopertube.data.local.PlayableChannel
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.data.local.RecentDao
import com.jaseruss.coopertube.data.local.RecentVideo
import com.jaseruss.coopertube.data.local.VideoDao
import com.jaseruss.coopertube.data.local.VideoSource
import com.jaseruss.coopertube.data.local.WhitelistType
import com.jaseruss.coopertube.data.local.WhitelistedChannel
import com.jaseruss.coopertube.data.local.WhitelistedVideo
import com.jaseruss.coopertube.data.remote.ChannelInfo
import com.jaseruss.coopertube.data.remote.VideoInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** One line on the whitelist page. */
data class WhitelistRow(
    val id: String,
    val title: String,
    val isLocal: Boolean,
    val isOnGitHub: Boolean,
    val isEnabled: Boolean,
)

class WhitelistRepository(
    private val channelDao: ChannelDao,
    private val videoDao: VideoDao,
    private val gitHubWhitelistDao: GitHubWhitelistDao,
    private val favouriteDao: FavouriteDao,
    private val recentDao: RecentDao,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Enabled channels from both lists. */
    val channels: Flow<List<PlayableChannel>> = channelDao.observePlayable()

    fun latestVideos(limit: Int): Flow<List<PlayableVideo>> = videoDao.observeLatest(limit)

    fun channelVideos(channelId: String, limit: Int): Flow<List<PlayableVideo>> =
        videoDao.observeChannel(channelId, limit)

    fun channelVideoCount(channelId: String): Flow<Int> = videoDao.observeChannelCount(channelId)

    val idsHiddenFromLatest: Flow<Set<String>> = channelDao.observeHiddenFromLatest().map { it.toSet() }

    /** Only changes what the latest videos list, never what may be watched. */
    suspend fun setShownInLatest(channelId: String, isShown: Boolean) {
        val channel = ChannelHiddenFromLatest(channelId)
        if (isShown) channelDao.showInLatest(channel) else channelDao.hideFromLatest(channel)
    }

    val favouriteIds: Flow<Set<String>> = favouriteDao.observeIds().map { it.toSet() }

    fun favouriteVideos(limit: Int): Flow<List<PlayableVideo>> = favouriteDao.observePlayable(limit)

    suspend fun setFavourite(videoId: String, isFavourite: Boolean) =
        if (isFavourite) favouriteDao.add(FavouriteVideo(videoId, now())) else favouriteDao.remove(videoId)

    /** The last [MAX_RECENT] videos that were watched, newest first. */
    val recentVideos: Flow<List<PlayableVideo>> = recentDao.observePlayable()

    suspend fun addRecent(videoId: String) = recentDao.add(RecentVideo(videoId, now()), keep = MAX_RECENT)

    val channelRows: Flow<List<WhitelistRow>> = combine(
        channelDao.observeAll(),
        gitHubWhitelistDao.observeAll(),
        channels,
    ) { local, gitHub, playable ->
        val titles = playable.associate { it.channelId to it.title }
        rows(
            local.map { WhitelistRow(it.channelId, it.title, true, false, it.enabled) },
            gitHub.filter { it.type == WhitelistType.CHANNEL },
            titles,
        )
    }

    val videoRows: Flow<List<WhitelistRow>> = combine(
        videoDao.observeManual(),
        gitHubWhitelistDao.observeAll(),
    ) { local, gitHub ->
        rows(
            local.map { WhitelistRow(it.videoId, it.title ?: it.videoId, true, false, it.enabled) },
            gitHub.filter { it.type == WhitelistType.VIDEO },
            titles = emptyMap(),
        )
    }

    private fun rows(local: List<WhitelistRow>, gitHub: List<GitHubWhitelistEntry>, titles: Map<String, String>) =
        gitHub.map { it.youtubeId }.toSet().let { gitHubIds ->
            val localIds = local.map { it.id }.toSet()
            local.map { it.copy(isOnGitHub = it.id in gitHubIds) } +
                gitHub.filterNot { it.youtubeId in localIds }.map {
                    WhitelistRow(it.youtubeId, titles[it.youtubeId] ?: it.title ?: it.youtubeId, false, true, true)
                }
        }

    suspend fun addChannel(channel: ChannelInfo) = channelDao.upsert(
        WhitelistedChannel(
            channelId = channel.channelId,
            handle = channel.url.substringAfterLast('/').takeIf { it.startsWith("@") },
            title = channel.title,
            thumbnailUrl = channel.thumbnailUrl,
            addedAt = now(),
        ),
    )

    suspend fun setChannelEnabled(channelId: String, enabled: Boolean) = channelDao.setEnabled(channelId, enabled)

    /** The channel's saved videos stay in the database, where nothing can show or play them. */
    suspend fun removeChannel(channelId: String) = channelDao.delete(channelId)

    suspend fun addVideo(videoId: String, info: VideoInfo) {
        val saved = videoDao.getVideo(videoId)
        videoDao.upsert(
            saved?.copy(source = VideoSource.MANUAL, enabled = true) ?: WhitelistedVideo(
                videoId = videoId,
                channelId = null,
                title = info.title,
                channelTitle = info.channelTitle,
                publishedAt = null,
                channelOrder = null,
                addedAt = now(),
                source = VideoSource.MANUAL,
            ),
        )
    }

    suspend fun setVideoEnabled(videoId: String, enabled: Boolean) = videoDao.setEnabled(videoId, enabled)

    /** Takes back what [addVideo] did. A video its channel or GitHub also allows goes back to being one of theirs. */
    suspend fun removeVideo(videoId: String) {
        val saved = videoDao.getManualVideo(videoId) ?: return
        if (saved.channelId != null || gitHubWhitelistDao.hasVideo(videoId)) {
            videoDao.upsert(saved.copy(source = VideoSource.CHANNEL_SYNC, enabled = true))
        } else {
            videoDao.delete(videoId)
        }
    }

    suspend fun playableVideo(videoId: String): PlayableVideo? = videoDao.getPlayable(videoId)

    /**
     * The gatekeeper: nothing plays unless this returns true.
     *
     * Either list is enough. An entry on GitHub stays allowed even if the same entry is disabled
     * locally, and a video from an allowed channel stays allowed even if it is disabled by itself.
     */
    suspend fun isVideoAllowed(videoId: String): Boolean {
        val manual = videoDao.getManualVideo(videoId)
        if (manual != null && manual.enabled) return true
        if (gitHubWhitelistDao.hasVideo(videoId)) return true

        val channelId = videoDao.getVideo(videoId)?.channelId ?: return false
        val channel = channelDao.getChannel(channelId)
        if (channel != null && channel.enabled) return true
        return gitHubWhitelistDao.hasChannel(channelId)
    }

    companion object {
        const val MAX_RECENT = 15
    }
}
