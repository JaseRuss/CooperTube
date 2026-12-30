package com.jaseruss.coopertube.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavouriteDao {
    /** Favourites that may be played, with the one added last at the top. */
    @Query(
        """
        SELECT playable_videos.* FROM playable_videos
        JOIN favourite_videos ON favourite_videos.videoId = playable_videos.videoId
        ORDER BY favourite_videos.addedAt DESC LIMIT :limit
        """,
    )
    fun observePlayable(limit: Int): Flow<List<PlayableVideo>>

    @Query("SELECT videoId FROM favourite_videos")
    fun observeIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(favourite: FavouriteVideo)

    @Query("DELETE FROM favourite_videos WHERE videoId = :videoId")
    suspend fun remove(videoId: String)
}
