package com.jaseruss.coopertube.data.local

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
    val lastSyncedAt: Long? = null,
)

/**
 * A video added by hand, or one pulled from a whitelisted channel.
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
