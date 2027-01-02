package com.jaseruss.coopertube.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaseruss.coopertube.data.local.AppDatabase
import com.jaseruss.coopertube.data.local.GitHubWhitelistEntry
import com.jaseruss.coopertube.data.local.VideoSource
import com.jaseruss.coopertube.data.local.WhitelistType
import com.jaseruss.coopertube.data.local.WhitelistedVideo
import com.jaseruss.coopertube.data.remote.ChannelInfo
import com.jaseruss.coopertube.data.remote.FeedVideo
import com.jaseruss.coopertube.data.remote.PlaylistIdLoader
import com.jaseruss.coopertube.data.remote.PlaylistIds
import com.jaseruss.coopertube.data.remote.VideoInfo
import com.jaseruss.coopertube.data.remote.YouTubeMetadataProvider
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ChannelSyncerTest {
    private val channelId = "UCboys"
    private val channelUrl = "https://www.youtube.com/@OutdoorBoys"

    /** Who owns each video. A video that isn't here is private or deleted. */
    private val owners = mutableMapOf<String, String?>()
    private val lists = mutableMapOf<String, PlaylistIds>()
    private var latest = emptyList<FeedVideo>()
    private var isFeedDown = false
    private var ownPlaylists = emptyList<String>()
    private val lookups = mutableListOf<String>()
    private var failLookupsAfter = Int.MAX_VALUE
    private var time = 100L
    private val day = 24 * 60 * 60 * 1_000L

    private lateinit var db: AppDatabase
    private lateinit var syncer: ChannelSyncer

    private val metadata = object : YouTubeMetadataProvider {
        override suspend fun getVideo(videoId: String): VideoInfo? {
            if (lookups.size >= failLookupsAfter) throw IOException("offline")
            lookups += videoId
            return if (videoId in owners) VideoInfo("Title $videoId", "Someone", owners[videoId]) else null
        }
        override suspend fun isShort(videoId: String) = null
        override suspend fun getLatestVideos(channelId: String) =
            if (isFeedDown) throw IOException("error 503") else latest
        override suspend fun getChannel(channelId: String) =
            ChannelInfo(channelId, "Outdoor Boys", "https://img/a.jpg", channelUrl)
        override suspend fun getChannelByHandle(handle: String) = null
        override suspend fun getPlaylistIds(channelId: String) = ownPlaylists
    }

    private val playlistLoader = object : PlaylistIdLoader {
        override suspend fun load(playlistIds: List<String>) =
            playlistIds.associateWith { lists[it] ?: PlaylistIds(emptyList(), isComplete = true) }
    }

    @Before
    fun setUp() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
        syncer = ChannelSyncer(metadata, playlistLoader, db.channelDao(), db.videoDao(), now = { time })
        db.gitHubWhitelistDao().replaceAll(listOf(GitHubWhitelistEntry(WhitelistType.CHANNEL, channelId, null)))
    }

    @After
    fun tearDown() = db.close()

    private fun list(name: String, vararg videoIds: String, owner: String = channelUrl) {
        lists[name] = PlaylistIds(videoIds.toList(), isComplete = true)
        videoIds.forEach { owners.putIfAbsent(it, owner) }
    }

    private fun feedVideo(id: String, publishedAt: Long) =
        FeedVideo(id, channelId, "Title $id", "Outdoor Boys", publishedAt)

    private suspend fun shown() = db.videoDao().observeChannel(channelId, limit = 100).first().map { it.videoId }

    @Test
    fun `a pull merges every list once, in order`() = runTest {
        list("UUboys", "a", "b")
        list("UULFboys", "b", "c")
        list("UUSHboys", "a", "s")
        list("UULPboys", "p", "c")
        ownPlaylists = listOf("PL1", "PL2")
        list("PL1", "c", "x")
        list("PL2", "x", "y")
        syncer.pullAll(channelId)
        assertEquals(listOf("a", "b", "c", "s", "p", "x", "y"), shown())
        assertEquals(7, lookups.size)
        assertEquals(100L, db.channelDao().getDetails(channelId)?.lastFullPullAt)
    }

    @Test
    fun `videos that belong to someone else are never saved`() = runTest {
        list("UUboys", "mine")
        ownPlaylists = listOf("PL1")
        list("PL1", "theirs", owner = "https://www.youtube.com/@SomeoneElse")
        syncer.pullAll(channelId)
        assertEquals(listOf("mine"), shown())
        assertNull(db.videoDao().getVideo("theirs"))
    }

    @Test
    fun `videos with no known owner, and unavailable ones, are left out`() = runTest {
        list("UUboys", "ok", "unknown")
        owners["unknown"] = null
        lists["UULFboys"] = PlaylistIds(listOf("private"), isComplete = true)
        syncer.pullAll(channelId)
        assertEquals(listOf("ok"), shown())
    }

    @Test
    fun `the owner check ignores capitals and percent-encoding`() = runTest {
        list("UUboys", "a", owner = "http://youtube.com/%40outdoorboys/")
        syncer.pullAll(channelId)
        assertEquals(listOf("a"), shown())
    }

    @Test
    fun `an interrupted pull keeps what it had and only looks up the rest next time`() = runTest {
        val ids = (1..60).map { "v$it" }.toTypedArray()
        list("UUboys", *ids)
        failLookupsAfter = 30
        try {
            syncer.pullAll(channelId)
            fail("The pull should have stopped")
        } catch (_: IOException) {
        }
        assertEquals(25, shown().size)
        assertNull(db.channelDao().getDetails(channelId)?.lastFullPullAt)

        failLookupsAfter = Int.MAX_VALUE
        lookups.clear()
        syncer.pullAll(channelId)
        assertEquals(ids.toList(), shown())
        assertEquals(35, lookups.size)
    }

    @Test
    fun `a pull with a list that timed out isn't marked as finished`() = runTest {
        list("UUboys", "a")
        lists["UUSHboys"] = PlaylistIds(emptyList(), isComplete = false)
        syncer.pullAll(channelId)
        assertEquals(listOf("a"), shown())
        assertNull(db.channelDao().getDetails(channelId)?.lastFullPullAt)
    }

    @Test
    fun `new videos from the feed come first, and only the first refresh asks for a pull`() = runTest {
        list("UUboys", "b", "a")
        latest = listOf(feedVideo("b", 20), feedVideo("a", 10))
        assertTrue(syncer.refresh(channelId))
        syncer.pullAll(channelId)

        latest = listOf(feedVideo("c", 30), feedVideo("b", 20))
        assertFalse(syncer.refresh(channelId))
        assertEquals(listOf("c", "b", "a"), shown())
    }

    @Test
    fun `a feed with nothing familiar asks for another pull`() = runTest {
        list("UUboys", "a")
        syncer.pullAll(channelId)
        latest = listOf(feedVideo("z", 90), feedVideo("y", 80))
        assertTrue(syncer.refresh(channelId))
    }

    @Test
    fun `a video added by hand joins its channel but stays manual`() = runTest {
        db.videoDao().upsert(
            WhitelistedVideo("a", null, "My title", null, null, null, addedAt = 1, VideoSource.MANUAL),
        )
        list("UUboys", "a")
        syncer.pullAll(channelId)
        val video = db.videoDao().getVideo("a")
        assertNotNull(video)
        assertEquals(VideoSource.MANUAL, video?.source)
        assertEquals("My title", video?.title)
        assertEquals(listOf("a"), shown())
    }

    @Test
    fun `nothing is shown once the channel leaves the whitelist`() = runTest {
        list("UUboys", "a", "b")
        syncer.pullAll(channelId)
        db.gitHubWhitelistDao().replaceAll(emptyList())
        assertTrue(shown().isEmpty())
        assertTrue(db.videoDao().observeLatest(limit = 10).first().isEmpty())
    }

    private suspend fun onHome() = db.videoDao().observeLatest(100).first().map { it.videoId }

    @Test
    fun `a new channel gets its latest videos while the feed is down`() = runTest {
        isFeedDown = true
        list("UUboys", *Array(20) { "v$it" })
        owners["v3"] = "https://www.youtube.com/@Stranger"
        assertTrue(syncer.refresh(channelId))
        assertEquals((0 until 15).filter { it != 3 }.map { "v$it" }, onHome())
    }

    @Test
    fun `a new video found while the feed is down gets its real date later`() = runTest {
        latest = listOf(feedVideo("b", 50), feedVideo("a", 40))
        syncer.refresh(channelId)
        isFeedDown = true
        list("UUboys", "c", "b", "a")
        syncer.refresh(channelId)
        assertEquals(listOf("c"), lookups)
        assertEquals(listOf("c", "b", "a"), onHome())
        isFeedDown = false
        latest = listOf(feedVideo("c", 60), feedVideo("b", 50))
        syncer.refresh(channelId)
        assertEquals(60L, db.videoDao().getVideo("c")?.publishedAt)
    }

    @Test
    fun `a channel is left alone for 24 hours after a full pull`() = runTest {
        list("UUboys", "a")
        assertTrue(syncer.isDue(channelId))
        assertTrue(syncer.refresh(channelId))
        assertTrue(syncer.isDue(channelId))
        syncer.pullAll(channelId)
        assertFalse(syncer.isDue(channelId))
        time += day - 1
        assertFalse(syncer.isDue(channelId))
        time += 1
        assertTrue(syncer.isDue(channelId))
    }

    @Test
    fun `a refresh that needs no pull starts another 24 hours`() = runTest {
        list("UUboys", "a")
        syncer.pullAll(channelId)
        time += day
        latest = listOf(feedVideo("a", 10))
        assertFalse(syncer.refresh(channelId))
        assertFalse(syncer.isDue(channelId))
    }

    @Test
    fun `a sync that failed or was incomplete is tried again`() = runTest {
        list("UUboys", "a")
        failLookupsAfter = 0
        try {
            syncer.pullAll(channelId)
            fail("The pull should have stopped")
        } catch (_: IOException) {
        }
        assertTrue(syncer.isDue(channelId))

        failLookupsAfter = Int.MAX_VALUE
        lists["UUSHboys"] = PlaylistIds(emptyList(), isComplete = false)
        syncer.pullAll(channelId)
        assertTrue(syncer.isDue(channelId))
    }

    @Test
    fun `a clock set back doesn't stop a channel from syncing`() = runTest {
        list("UUboys", "a")
        syncer.pullAll(channelId)
        time = 50
        assertTrue(syncer.isDue(channelId))
    }

    @Test
    fun `reports the feed's problem when nothing else works either`() = runTest {
        isFeedDown = true
        try {
            syncer.refresh(channelId)
            fail("Expected an error")
        } catch (e: IOException) {
            assertEquals("error 503", e.message)
        }
    }
}
