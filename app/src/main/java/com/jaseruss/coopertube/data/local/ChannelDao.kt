package com.jaseruss.coopertube.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ChannelDao {
    @Query("SELECT * FROM whitelisted_channels ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<WhitelistedChannel>>

    @Query("SELECT * FROM whitelisted_channels WHERE channelId = :channelId")
    suspend fun getChannel(channelId: String): WhitelistedChannel?

    @Upsert
    suspend fun upsert(channel: WhitelistedChannel)

    @Query("UPDATE whitelisted_channels SET enabled = :enabled WHERE channelId = :channelId")
    suspend fun setEnabled(channelId: String, enabled: Boolean)

    @Query("DELETE FROM whitelisted_channels WHERE channelId = :channelId")
    suspend fun delete(channelId: String)

    /** Enabled channels from both lists, each once. */
    @Query(
        """
        SELECT ids.channelId AS channelId,
            COALESCE(d.title, l.title, g.title, ids.channelId) AS title,
            COALESCE(d.thumbnailUrl, l.thumbnailUrl) AS thumbnailUrl
        FROM (
            SELECT channelId FROM whitelisted_channels WHERE enabled = 1
            UNION
            SELECT youtubeId FROM github_whitelist WHERE type = 'CHANNEL'
        ) AS ids
        LEFT JOIN channel_details d ON d.channelId = ids.channelId
        LEFT JOIN whitelisted_channels l ON l.channelId = ids.channelId
        LEFT JOIN github_whitelist g ON g.youtubeId = ids.channelId AND g.type = 'CHANNEL'
        ORDER BY title COLLATE NOCASE
        """,
    )
    fun observePlayable(): Flow<List<PlayableChannel>>

    @Query("SELECT * FROM channel_details WHERE channelId = :channelId")
    suspend fun getDetails(channelId: String): ChannelDetails?

    @Query("UPDATE channel_details SET lastSyncedAt = :at WHERE channelId = :channelId")
    suspend fun setLastSyncedAt(channelId: String, at: Long)

    @Upsert
    suspend fun upsertDetails(details: ChannelDetails)

    @Query("SELECT channelId FROM channels_hidden_from_latest")
    fun observeHiddenFromLatest(): Flow<List<String>>

    @Upsert
    suspend fun hideFromLatest(channel: ChannelHiddenFromLatest)

    @Delete
    suspend fun showInLatest(channel: ChannelHiddenFromLatest)
}
