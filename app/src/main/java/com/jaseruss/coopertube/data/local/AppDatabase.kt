package com.jaseruss.coopertube.data.local

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WhitelistedChannel::class,
        WhitelistedVideo::class,
        GitHubWhitelistEntry::class,
        ChannelDetails::class,
        FavouriteVideo::class,
        RecentVideo::class,
        ChannelHiddenFromLatest::class,
    ],
    views = [PlayableVideo::class],
    version = 5,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun channelDao(): ChannelDao
    abstract fun videoDao(): VideoDao
    abstract fun gitHubWhitelistDao(): GitHubWhitelistDao
    abstract fun favouriteDao(): FavouriteDao
    abstract fun recentDao(): RecentDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "coopertube.db").build()
    }
}
