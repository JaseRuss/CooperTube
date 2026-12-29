package com.jaseruss.coopertube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
}
