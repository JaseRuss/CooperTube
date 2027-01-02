package com.jaseruss.coopertube.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Updates install by themselves, so one that lost the whitelist would do it on every device. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `an update from version 1 keeps what was saved`() = runTest {
        createVersion(1).use {
            it.execSQL("INSERT INTO whitelisted_channels VALUES ('channel', '@handle', 'Title', NULL, 1, 5)")
            it.execSQL(
                "INSERT INTO whitelisted_videos VALUES " +
                    "('video', 'channel', 'Title', NULL, NULL, 0, 5, 'CHANNEL_SYNC', 1, 0)",
            )
        }
        val db = AppDatabase.create(context)
        assertEquals("Title", db.channelDao().getChannel("channel")?.title)
        db.favouriteDao().add(FavouriteVideo("video", addedAt = 6))
        assertEquals(listOf("video"), db.favouriteDao().observePlayable(10).first().map { it.videoId })
        db.close()
    }

    @Test
    fun `an update from version 2 keeps favourites`() = runTest {
        createVersion(2).use {
            it.execSQL(
                "INSERT INTO whitelisted_videos VALUES " +
                    "('video', NULL, 'Title', NULL, NULL, NULL, 5, 'MANUAL', 1, 0)",
            )
            it.execSQL("INSERT INTO favourite_videos VALUES ('video', 6)")
        }
        val db = AppDatabase.create(context)
        assertEquals(listOf("video"), db.favouriteDao().observePlayable(10).first().map { it.videoId })
        db.recentDao().add(RecentVideo("video", watchedAt = 7), keep = 15)
        assertEquals(listOf("video"), db.recentDao().observePlayable().first().map { it.videoId })
        db.close()
    }

    @Test
    fun `an update from version 3 keeps channel details and lets the channel sync`() = runTest {
        createVersion(3).use {
            it.execSQL("INSERT INTO channel_details VALUES ('channel', 'Title', NULL, 5)")
        }
        val db = AppDatabase.create(context)
        assertEquals(ChannelDetails("channel", "Title", null, 5, null), db.channelDao().getDetails("channel"))
        db.close()
    }

    @Test
    fun `an update from version 4 keeps the sync time and hides no channel`() = runTest {
        createVersion(4).use {
            it.execSQL("INSERT INTO channel_details VALUES ('channel', 'Title', NULL, 5, 6)")
        }
        val db = AppDatabase.create(context)
        assertEquals(6L, db.channelDao().getDetails("channel")?.lastSyncedAt)
        assertEquals(emptyList<String>(), db.channelDao().observeHiddenFromLatest().first())
        db.close()
    }

    /** Builds the database just as an older version of it did, from the schema saved back then. */
    private fun createVersion(number: Int): SQLiteDatabase {
        val schema = JSONObject(File("schemas/${AppDatabase::class.java.name}/$number.json").readText())
            .getJSONObject("database")
        val file = context.getDatabasePath("coopertube.db").apply { parentFile?.mkdirs() }
        return SQLiteDatabase.openOrCreateDatabase(file, null).apply {
            schema.getJSONArray("entities").objects().forEach { table ->
                val name = table.getString("tableName")
                execSQL(table.getString("createSql").replace("\${TABLE_NAME}", name))
                table.optJSONArray("indices")?.objects()?.forEach {
                    execSQL(it.getString("createSql").replace("\${TABLE_NAME}", name))
                }
            }
            schema.getJSONArray("views").objects().forEach {
                execSQL(it.getString("createSql").replace("\${VIEW_NAME}", it.getString("viewName")))
            }
            schema.getJSONArray("setupQueries").let { queries ->
                (0 until queries.length()).forEach { execSQL(queries.getString(it)) }
            }
            version = number
        }
    }

    private fun JSONArray.objects() = (0 until length()).map(::getJSONObject)
}
