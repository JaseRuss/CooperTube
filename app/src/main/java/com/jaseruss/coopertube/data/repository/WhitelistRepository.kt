package com.jaseruss.coopertube.data.repository

import com.jaseruss.coopertube.data.local.ChannelDao
import com.jaseruss.coopertube.data.local.GitHubWhitelistDao
import com.jaseruss.coopertube.data.local.PlayableChannel
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.data.local.VideoDao
import kotlinx.coroutines.flow.Flow

class WhitelistRepository(
    private val channelDao: ChannelDao,
    private val videoDao: VideoDao,
    private val gitHubWhitelistDao: GitHubWhitelistDao,
) {
    /** Enabled channels from both lists. */
    val channels: Flow<List<PlayableChannel>> = channelDao.observePlayable()

    fun latestVideos(limit: Int): Flow<List<PlayableVideo>> = videoDao.observeLatest(limit)

    fun channelVideos(channelId: String, limit: Int): Flow<List<PlayableVideo>> =
        videoDao.observeChannel(channelId, limit)

    fun channelVideoCount(channelId: String): Flow<Int> = videoDao.observeChannelCount(channelId)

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
}
