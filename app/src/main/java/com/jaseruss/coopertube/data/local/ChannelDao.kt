package com.jaseruss.coopertube.data.local

import androidx.room.Dao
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
}
