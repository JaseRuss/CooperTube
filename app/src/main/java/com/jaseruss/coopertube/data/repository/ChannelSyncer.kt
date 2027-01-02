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
    /** False for 24 hours after a successful sync. A sync that failed or was cut short doesn't count. */
    suspend fun isDue(channelId: String): Boolean {
        val lastSyncedAt = channelDao.getDetails(channelId)?.lastSyncedAt ?: return true
        // A time in the future means the device's clock was changed, and must not block syncing
        return now() - lastSyncedAt !in 0 until SYNC_INTERVAL_MS
    }

    /** Saves the channel's latest videos. Returns true if a full pull is needed as well. */
    suspend fun refresh(channelId: String): Boolean {
        val saved = videoDao.getIdsForChannel(channelId).toSet()
        val latestIds = try {
            val latest = metadata.getLatestVideos(channelId)
            videoDao.saveChannelVideos(
                latest.map { video(it.videoId, channelId, it.title, it.channelTitle, it.publishedAt) },
            )
            latest.map { it.videoId }
        } catch (feedProblem: IOException) {
            saveLatestUploads(channelId, saved) ?: throw feedProblem
        }
        // If none of them were known, there may be more new videos than the feed shows
        val missedSome = latestIds.isNotEmpty() && latestIds.none { it in saved }
        val needsPull = missedSome || channelDao.getDetails(channelId)?.lastFullPullAt == null
        if (!needsPull) channelDao.setLastSyncedAt(channelId, now())
        return needsPull
    }

    /**
     * Does the feed's job while it is down, which happens at times. Returns the latest videos' IDs, or null
     * if this way fails as well.
     */
    private suspend fun saveLatestUploads(channelId: String, saved: Set<String>): List<String>? {
        val uploads = AUTOMATIC_PLAYLISTS.first() + channelId.removePrefix("UC")
        val latestIds = playlists.load(listOf(uploads))[uploads]?.videoIds.orEmpty().take(FEED_SIZE)
        if (latestIds.isEmpty()) return null
        val channel = metadata.getChannel(channelId) ?: return null
        // This list has no dates. "Just now" keeps new videos on top until the feed brings the real ones.
        val newVideos = lookUp(latestIds.filterNot { it in saved }, channelId, channel.url)
            .mapIndexed { index, video -> video.copy(publishedAt = now() - index) }
        videoDao.saveChannelVideos(newVideos)
        return latestIds
    }

    /**
     * Saves every video that can be reached without an API key: the channel's automatic playlists,
     * then the playlists it made itself. Videos are saved as it goes, so an interrupted pull picks up
     * where it stopped.
     */
    suspend fun pullAll(channelId: String, onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }) {
        val channel = metadata.getChannel(channelId)
            ?: throw IOException("YouTube has no channel with the ID $channelId")
        val earlier = channelDao.getDetails(channelId)
        val details = ChannelDetails(
            channelId, channel.title, channel.thumbnailUrl, earlier?.lastFullPullAt, earlier?.lastSyncedAt,
        )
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
            channelDao.upsertDetails(details.copy(lastFullPullAt = now(), lastSyncedAt = now()))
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
        private const val SYNC_INTERVAL_MS = 24 * 60 * 60 * 1_000L
        private const val BATCH_SIZE = 25
        private const val FEED_SIZE = 15
        private const val PARALLEL_LOOKUPS = 5

        /** Handles can be written with or without percent-encoding, and capitals don't matter. */
        private fun isSameUrl(a: String, b: String) = normalise(a) == normalise(b)

        private fun normalise(url: String) =
            URLDecoder.decode(url, "UTF-8").substringAfter("://").removePrefix("www.").trimEnd('/').lowercase()
    }
}
