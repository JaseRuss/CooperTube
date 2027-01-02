package com.jaseruss.coopertube.data.local

import androidx.room.DatabaseView
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "whitelisted_channels")
data class WhitelistedChannel(
    /** Canonical ID starting with UC. */
    @PrimaryKey val channelId: String,
    val handle: String?,
    val title: String,
    val thumbnailUrl: String?,
    val enabled: Boolean = true,
    val addedAt: Long,
)

/**
 * A video added by hand, or one that came from a whitelisted channel or the GitHub list.
 *
 * Being in this table does not make a video playable. See [PlayableVideo].
 *
 * No thumbnail is stored: its address is built from [videoId] when a row is shown.
 */
@Entity(tableName = "whitelisted_videos", indices = [Index("channelId")])
data class WhitelistedVideo(
    @PrimaryKey val videoId: String,
    /** Null if the video was added by itself and its channel isn't known. */
    val channelId: String?,
    /** Null until the title has been looked up. */
    val title: String?,
    val channelTitle: String?,
    /** Known only for videos seen in the channel's RSS feed. */
    val publishedAt: Long?,
    /** Position in the channel's list, newest first. */
    val channelOrder: Int?,
    val addedAt: Long,
    val source: VideoSource,
    val enabled: Boolean = true,
    val lastPositionMs: Long = 0L,
)

enum class VideoSource { MANUAL, CHANNEL_SYNC }

/** Cached copy of whitelist.json from GitHub, kept apart from the local list. */
@Entity(tableName = "github_whitelist", primaryKeys = ["type", "youtubeId"])
data class GitHubWhitelistEntry(
    val type: WhitelistType,
    val youtubeId: String,
    val title: String?,
)

enum class WhitelistType { CHANNEL, VIDEO }

/** What YouTube says about a whitelisted channel, from either list, and whether its videos were pulled. */
@Entity(tableName = "channel_details")
data class ChannelDetails(
    @PrimaryKey val channelId: String,
    val title: String,
    val thumbnailUrl: String?,
    /** Null until every video that can be reached has been saved. */
    val lastFullPullAt: Long?,
    /** When everything the channel needed last succeeded. Null if that hasn't happened yet. */
    val lastSyncedAt: Long? = null,
)

/**
 * A channel whose videos are left out of the latest videos. They can still be watched from its own page. Kept
 * apart from both lists, so it works for channels from either one.
 */
@Entity(tableName = "channels_hidden_from_latest")
data class ChannelHiddenFromLatest(@PrimaryKey val channelId: String)

/** Being a favourite does not make a video playable, so one that leaves the whitelist is hidden, not lost. */
@Entity(tableName = "favourite_videos")
data class FavouriteVideo(
    @PrimaryKey val videoId: String,
    val addedAt: Long,
)

/** A video that was watched. Like a favourite, one that leaves the whitelist is hidden. */
@Entity(tableName = "recent_videos")
data class RecentVideo(
    @PrimaryKey val videoId: String,
    val watchedAt: Long,
)

/** Every saved video that may be shown and played. The rules match WhitelistRepository.isVideoAllowed. */
@DatabaseView(
    viewName = "playable_videos",
    value = """
        SELECT videoId, channelId, title, channelTitle, publishedAt, channelOrder, addedAt, source
        FROM whitelisted_videos
        WHERE (source = 'MANUAL' AND enabled = 1)
            OR videoId IN (SELECT youtubeId FROM github_whitelist WHERE type = 'VIDEO')
            OR channelId IN (SELECT channelId FROM whitelisted_channels WHERE enabled = 1)
            OR channelId IN (SELECT youtubeId FROM github_whitelist WHERE type = 'CHANNEL')
    """,
)
data class PlayableVideo(
    val videoId: String,
    val channelId: String?,
    val title: String?,
    val channelTitle: String?,
    val publishedAt: Long?,
    val channelOrder: Int?,
    val addedAt: Long,
    val source: VideoSource,
)

/** An enabled channel from either list. */
data class PlayableChannel(
    val channelId: String,
    val title: String,
    val thumbnailUrl: String?,
)
