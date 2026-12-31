package com.jaseruss.coopertube.data.remote

data class VideoInfo(val title: String, val channelTitle: String?, val channelUrl: String?)

/** [url] is the address that YouTube also gives as [VideoInfo.channelUrl] for the channel's videos. */
data class ChannelInfo(
    val channelId: String,
    val title: String,
    val thumbnailUrl: String?,
    val url: String,
)

/** Where titles and channel details come from. A YouTube Data API version could replace it later. */
interface YouTubeMetadataProvider {
    /** Null if the video is private, deleted, or not allowed to play outside YouTube. */
    suspend fun getVideo(videoId: String): VideoInfo?

    /** Null if YouTube doesn't say. */
    suspend fun isShort(videoId: String): Boolean?

    /** The channel's latest videos, newest first. */
    suspend fun getLatestVideos(channelId: String): List<FeedVideo>

    /** Null if there is no such channel. */
    suspend fun getChannel(channelId: String): ChannelInfo?

    /** [handle] includes its @. Null if there is no such channel. */
    suspend fun getChannelByHandle(handle: String): ChannelInfo?

    /** IDs of the playlists the channel has made itself. */
    suspend fun getPlaylistIds(channelId: String): List<String>
}
