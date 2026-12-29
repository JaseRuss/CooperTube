package com.jaseruss.coopertube.data.repository

import com.jaseruss.coopertube.data.local.ChannelDao
import com.jaseruss.coopertube.data.local.ChannelDetails
import com.jaseruss.coopertube.data.local.VideoDao
import com.jaseruss.coopertube.data.local.VideoSource
import com.jaseruss.coopertube.data.local.WhitelistedVideo
import com.jaseruss.coopertube.data.remote.PlaylistIdLoader
import com.jaseruss.coopertube.data.remote.YouTubeMetadataProvider
import java.io.IOException
import java.net.URLDecoder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Saves the IDs and titles of a channel's videos. Thumbnails are never downloaded here. */
class ChannelSyncer(
    private val metadata: YouTubeMetadataProvider,
    private val playlists: PlaylistIdLoader,
    private val channelDao: ChannelDao,
    private val videoDao: VideoDao,
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Saves the channel's latest videos. Returns true if a full pull is needed as well. */
    suspend fun refresh(channelId: String): Boolean {
        val latest = metadata.getLatestVideos(channelId)
        val saved = videoDao.getIdsForChannel(channelId).toSet()
        videoDao.saveChannelVideos(
            latest.map { video(it.videoId, channelId, it.title, it.channelTitle, it.publishedAt) },
        )
        // If none of them were known, there may be more new videos than the feed shows
        val missedSome = latest.isNotEmpty() && latest.none { it.videoId in saved }
        return missedSome || channelDao.getDetails(channelId)?.lastFullPullAt == null
    }

    /**
     * Saves every video that can be reached without an API key: the channel's automatic playlists,
     * then the playlists it made itself. Videos are saved as it goes, so an interrupted pull picks up
     * where it stopped.
     */
    suspend fun pullAll(channelId: String, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }) {
        val channel = metadata.getChannel(channelId)
            ?: throw IOException("YouTube has no channel with the ID $channelId")
        val earlierPull = channelDao.getDetails(channelId)?.lastFullPullAt
        val details = ChannelDetails(channelId, channel.title, channel.thumbnailUrl, earlierPull)
        channelDao.upsertDetails(details)

        val automatic = AUTOMATIC_PLAYLISTS.map { it + channelId.removePrefix("UC") }
        val playlistIds = automatic + metadata.getPlaylistIds(channelId)
        val lists = playlists.load(playlistIds)
        if (lists[automatic.first()]?.videoIds.isNullOrEmpty()) {
            throw IOException("YouTube didn't list any videos for ${channel.title}")
        }

        val videoIds = playlistIds.flatMap { lists[it]?.videoIds.orEmpty() }.distinct()
        val saved = videoDao.getIdsForChannel(channelId).toSet()
        val missing = videoIds.filterNot { it in saved }
        onProgress(videoIds.size - missing.size, videoIds.size)
        missing.chunked(BATCH_SIZE).forEachIndexed { index, batch ->
            videoDao.saveChannelVideos(lookUp(batch, channelId, channel.url))
            onProgress(videoIds.size - missing.size + index * BATCH_SIZE + batch.size, videoIds.size)
        }
        videoDao.setChannelOrder(videoIds)

        if (lists.values.all { it.isComplete }) {
            channelDao.upsertDetails(details.copy(lastFullPullAt = now()))
        }
    }

    /**
     * Gets titles, and drops videos that can't be played or that belong to someone else. A channel's
     * own playlists can include other people's videos, and those are not whitelisted.
     */
    private suspend fun lookUp(videoIds: List<String>, channelId: String, channelUrl: String) =
        coroutineScope {
            val permits = Semaphore(PARALLEL_LOOKUPS)
            videoIds.map { id -> async { id to permits.withPermit { metadata.getVideo(id) } } }
                .awaitAll()
                .mapNotNull { (id, info) ->
                    info?.takeIf { it.channelUrl != null && isSameUrl(it.channelUrl, channelUrl) }
                        ?.let { video(id, channelId, it.title, it.channelTitle, publishedAt = null) }
                }
        }

    private fun video(id: String, channelId: String, title: String, channelTitle: String?, publishedAt: Long?) =
        WhitelistedVideo(
            videoId = id,
            channelId = channelId,
            title = title,
            channelTitle = channelTitle,
            publishedAt = publishedAt,
            channelOrder = null,
            addedAt = now(),
            source = VideoSource.CHANNEL_SYNC,
        )

    companion object {
        /** Prefixes for all uploads, regular videos, Shorts and most popular. All but UU are undocumented. */
        val AUTOMATIC_PLAYLISTS = listOf("UU", "UULF", "UUSH", "UULP")
        private const val BATCH_SIZE = 25
        private const val PARALLEL_LOOKUPS = 5

        /** Handles can be written with or without percent-encoding, and capitals don't matter. */
        private fun isSameUrl(a: String, b: String) = normalise(a) == normalise(b)

        private fun normalise(url: String) =
            URLDecoder.decode(url, "UTF-8").substringAfter("://").removePrefix("www.").trimEnd('/').lowercase()
    }
}
