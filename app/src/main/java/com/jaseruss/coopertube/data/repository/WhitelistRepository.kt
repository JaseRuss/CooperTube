package com.jaseruss.coopertube.data.repository

import com.jaseruss.coopertube.data.local.ChannelDao
import com.jaseruss.coopertube.data.local.GitHubWhitelistDao
import com.jaseruss.coopertube.data.local.VideoDao
import com.jaseruss.coopertube.data.local.WhitelistType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class WhitelistCounts(val channels: Int, val videos: Int)

class WhitelistRepository(
    private val channelDao: ChannelDao,
    private val videoDao: VideoDao,
    private val gitHubWhitelistDao: GitHubWhitelistDao,
) {
    /** Enabled entries across the local and GitHub lists. An entry on both counts once. */
    val counts: Flow<WhitelistCounts> = combine(
        channelDao.observeAll(),
        videoDao.observeManual(),
        gitHubWhitelistDao.observeAll(),
    ) { channels, videos, gitHub ->
        val (gitHubChannels, gitHubVideos) = gitHub.partition { it.type == WhitelistType.CHANNEL }
        WhitelistCounts(
            channels = (channels.filter { it.enabled }.map { it.channelId } +
                gitHubChannels.map { it.youtubeId }).toSet().size,
            videos = (videos.filter { it.enabled }.map { it.videoId } +
                gitHubVideos.map { it.youtubeId }).toSet().size,
        )
    }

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
