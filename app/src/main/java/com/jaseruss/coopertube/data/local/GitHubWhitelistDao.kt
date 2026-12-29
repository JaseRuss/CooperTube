package com.jaseruss.coopertube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface GitHubWhitelistDao {
    @Query("SELECT * FROM github_whitelist")
    fun observeAll(): Flow<List<GitHubWhitelistEntry>>

    @Query("SELECT EXISTS(SELECT 1 FROM github_whitelist WHERE type = 'VIDEO' AND youtubeId = :videoId)")
    suspend fun hasVideo(videoId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM github_whitelist WHERE type = 'CHANNEL' AND youtubeId = :channelId)")
    suspend fun hasChannel(channelId: String): Boolean

    @Query("SELECT * FROM github_whitelist WHERE type = 'VIDEO'")
    suspend fun getVideos(): List<GitHubWhitelistEntry>

    /** Swaps in a new copy of the list, so entries removed on GitHub stop being playable. */
    @Transaction
    suspend fun replaceAll(entries: List<GitHubWhitelistEntry>) {
        clear()
        insert(entries)
    }

    @Query("DELETE FROM github_whitelist")
    suspend fun clear()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entries: List<GitHubWhitelistEntry>)
}
