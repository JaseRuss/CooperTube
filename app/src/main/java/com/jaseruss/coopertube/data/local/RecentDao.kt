package com.jaseruss.coopertube.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentDao {
    /** Recent videos that may be played, with the one watched last at the top. */
    @Query(
        """
        SELECT playable_videos.* FROM playable_videos
        JOIN recent_videos ON recent_videos.videoId = playable_videos.videoId
        ORDER BY recent_videos.watchedAt DESC
        """,
    )
    fun observePlayable(): Flow<List<PlayableVideo>>

    /** Saves the video as the one watched last, and forgets all but the last [keep]. */
    @Transaction
    suspend fun add(recent: RecentVideo, keep: Int) {
        upsert(recent)
        deleteAllBut(keep)
    }

    @Upsert
    suspend fun upsert(recent: RecentVideo)

    @Query(
        """
        DELETE FROM recent_videos
        WHERE videoId NOT IN (SELECT videoId FROM recent_videos ORDER BY watchedAt DESC LIMIT :keep)
        """,
    )
    suspend fun deleteAllBut(keep: Int)
}
