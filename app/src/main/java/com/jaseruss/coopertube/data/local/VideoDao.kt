package com.jaseruss.coopertube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {
    @Query("SELECT * FROM whitelisted_videos WHERE source = 'MANUAL' ORDER BY addedAt DESC")
    fun observeManual(): Flow<List<WhitelistedVideo>>

    @Query("SELECT * FROM whitelisted_videos WHERE videoId = :videoId")
    suspend fun getVideo(videoId: String): WhitelistedVideo?

    @Query("SELECT * FROM whitelisted_videos WHERE videoId = :videoId AND source = 'MANUAL'")
    suspend fun getManualVideo(videoId: String): WhitelistedVideo?

    @Upsert
    suspend fun upsert(video: WhitelistedVideo)

    /** Skips videos that are already saved, so a channel sync never overwrites one added by hand. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSynced(videos: List<WhitelistedVideo>)

    @Query("UPDATE whitelisted_videos SET enabled = :enabled WHERE videoId = :videoId")
    suspend fun setEnabled(videoId: String, enabled: Boolean)

    @Query("DELETE FROM whitelisted_videos WHERE videoId = :videoId")
    suspend fun delete(videoId: String)

    /** The newest videos across every channel that isn't hidden here, along with videos added one at a time. */
    @Query(
        """
        SELECT * FROM playable_videos
        WHERE (publishedAt IS NOT NULL OR channelId IS NULL OR source = 'MANUAL')
            AND (channelId IS NULL OR channelId NOT IN (SELECT channelId FROM channels_hidden_from_latest))
        ORDER BY COALESCE(publishedAt, addedAt) DESC LIMIT :limit
        """,
    )
    fun observeLatest(limit: Int): Flow<List<PlayableVideo>>

    /** Videos with a known date are the channel's newest. The rest follow in YouTube's order. */
    @Query(
        """
        SELECT * FROM playable_videos WHERE channelId = :channelId
        ORDER BY publishedAt IS NULL, publishedAt DESC, channelOrder IS NULL, channelOrder LIMIT :limit
        """,
    )
    fun observeChannel(channelId: String, limit: Int): Flow<List<PlayableVideo>>

    @Query("SELECT * FROM playable_videos WHERE videoId = :videoId")
    suspend fun getPlayable(videoId: String): PlayableVideo?

    @Query("SELECT COUNT(*) FROM playable_videos WHERE channelId = :channelId")
    fun observeChannelCount(channelId: String): Flow<Int>

    @Query("SELECT videoId FROM whitelisted_videos WHERE channelId = :channelId")
    suspend fun getIdsForChannel(channelId: String): List<String>

    /** Saves videos known to belong to a channel. One that was added by hand stays as it is, but joins the channel. */
    @Transaction
    suspend fun saveChannelVideos(videos: List<WhitelistedVideo>) {
        insertSynced(videos)
        videos.forEach { joinChannel(it.videoId, it.channelId, it.publishedAt) }
    }

    @Query(
        """
        UPDATE whitelisted_videos
        SET channelId = :channelId, publishedAt = COALESCE(:publishedAt, publishedAt)
        WHERE videoId = :videoId
        """,
    )
    suspend fun joinChannel(videoId: String, channelId: String?, publishedAt: Long?)

    @Transaction
    suspend fun setChannelOrder(videoIds: List<String>) {
        videoIds.forEachIndexed { index, videoId -> setChannelOrder(videoId, index) }
    }

    @Query("UPDATE whitelisted_videos SET channelOrder = :order WHERE videoId = :videoId")
    suspend fun setChannelOrder(videoId: String, order: Int)
}
