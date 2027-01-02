package com.jaseruss.coopertube.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaseruss.coopertube.data.local.AppDatabase
import com.jaseruss.coopertube.data.local.GitHubWhitelistEntry
import com.jaseruss.coopertube.data.local.VideoSource
import com.jaseruss.coopertube.data.local.WhitelistType
import com.jaseruss.coopertube.data.local.WhitelistedChannel
import com.jaseruss.coopertube.data.local.WhitelistedVideo
import com.jaseruss.coopertube.data.remote.VideoInfo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WhitelistRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repository: WhitelistRepository
    private var time = 100L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
        ).build()
        repository = WhitelistRepository(
            db.channelDao(), db.videoDao(), db.gitHubWhitelistDao(), db.favouriteDao(), db.recentDao(),
        ) { time++ }
    }

    @After
    fun tearDown() = db.close()

    private fun channel(id: String = "channel", enabled: Boolean = true) =
        WhitelistedChannel(id, null, "Title", null, enabled, addedAt = 1)

    private fun video(
        id: String = "video",
        source: VideoSource = VideoSource.MANUAL,
        channelId: String? = null,
        enabled: Boolean = true,
    ) = WhitelistedVideo(id, channelId, "Title", null, null, null, addedAt = 1, source, enabled)

    private suspend fun gitHub(vararg entries: Pair<WhitelistType, String>) =
        db.gitHubWhitelistDao().replaceAll(entries.map { GitHubWhitelistEntry(it.first, it.second, null) })

    @Test
    fun `an unknown video is blocked`() = runTest {
        assertFalse(repository.isVideoAllowed("video"))
    }

    @Test
    fun `a video added by hand is allowed only while enabled`() = runTest {
        db.videoDao().upsert(video())
        assertTrue(repository.isVideoAllowed("video"))
        db.videoDao().setEnabled("video", false)
        assertFalse(repository.isVideoAllowed("video"))
    }

    @Test
    fun `a synced video is allowed only while its channel is enabled`() = runTest {
        db.channelDao().upsert(channel())
        db.videoDao().insertSynced(listOf(video(source = VideoSource.CHANNEL_SYNC, channelId = "channel")))
        assertTrue(repository.isVideoAllowed("video"))
        db.channelDao().setEnabled("channel", false)
        assertFalse(repository.isVideoAllowed("video"))
    }

    @Test
    fun `a synced video is blocked once its channel is deleted`() = runTest {
        db.channelDao().upsert(channel())
        db.videoDao().insertSynced(listOf(video(source = VideoSource.CHANNEL_SYNC, channelId = "channel")))
        db.channelDao().delete("channel")
        assertFalse(repository.isVideoAllowed("video"))
    }

    @Test
    fun `a video on the GitHub list is allowed even if disabled locally`() = runTest {
        db.videoDao().upsert(video(enabled = false))
        gitHub(WhitelistType.VIDEO to "video")
        assertTrue(repository.isVideoAllowed("video"))
    }

    @Test
    fun `a video from a channel on the GitHub list is allowed`() = runTest {
        db.videoDao().insertSynced(listOf(video(source = VideoSource.CHANNEL_SYNC, channelId = "channel")))
        gitHub(WhitelistType.CHANNEL to "channel")
        assertTrue(repository.isVideoAllowed("video"))
    }

    @Test
    fun `a channel ID on the GitHub list does not allow a video with the same ID`() = runTest {
        gitHub(WhitelistType.CHANNEL to "video")
        assertFalse(repository.isVideoAllowed("video"))
    }

    @Test
    fun `an entry removed from GitHub is blocked after the next sync`() = runTest {
        gitHub(WhitelistType.VIDEO to "video")
        gitHub(WhitelistType.VIDEO to "other")
        assertFalse(repository.isVideoAllowed("video"))
        assertTrue(repository.isVideoAllowed("other"))
    }

    @Test
    fun `a channel sync keeps a video that was added by hand`() = runTest {
        db.videoDao().upsert(video())
        db.videoDao().insertSynced(listOf(video(source = VideoSource.CHANNEL_SYNC, channelId = "channel")))
        assertTrue(repository.isVideoAllowed("video"))
        assertEquals(VideoSource.MANUAL, db.videoDao().getVideo("video")?.source)
    }

    @Test
    fun `the channel list combines both lists without showing one twice`() = runTest {
        db.channelDao().upsert(channel("local"))
        db.channelDao().upsert(channel("both"))
        db.channelDao().upsert(channel("disabled", enabled = false))
        gitHub(WhitelistType.CHANNEL to "both", WhitelistType.CHANNEL to "github", WhitelistType.VIDEO to "video")
        assertEquals(
            setOf("local", "both", "github"),
            repository.channels.first().map { it.channelId }.toSet(),
        )
        assertEquals(3, repository.channels.first().size)
    }

    @Test
    fun `the screens show exactly the videos that are allowed to play`() = runTest {
        db.channelDao().upsert(channel("on"))
        db.channelDao().upsert(channel("off", enabled = false))
        gitHub(WhitelistType.CHANNEL to "github", WhitelistType.VIDEO to "single")
        val videos = listOf(
            video("manual"),
            video("manualOff", enabled = false),
            video("manualOffButChannelOn", channelId = "on", enabled = false),
            video("fromOn", VideoSource.CHANNEL_SYNC, "on"),
            video("fromOff", VideoSource.CHANNEL_SYNC, "off"),
            video("fromGitHub", VideoSource.CHANNEL_SYNC, "github"),
            video("fromRemoved", VideoSource.CHANNEL_SYNC, "removed"),
            video("single", VideoSource.CHANNEL_SYNC),
            video("noLongerListed", VideoSource.CHANNEL_SYNC),
        )
        videos.forEach { db.videoDao().upsert(it) }
        val allowed = videos.map { it.videoId }.filter { repository.isVideoAllowed(it) }.toSet()
        val shown = videos.map { it.videoId }.filter { repository.playableVideo(it) != null }.toSet()
        assertEquals(setOf("manual", "manualOffButChannelOn", "fromOn", "fromGitHub", "single"), allowed)
        assertEquals(allowed, shown)
    }

    @Test
    fun `adding and removing a single video`() = runTest {
        repository.addVideo("video", VideoInfo("Title", "Channel", null))
        assertTrue(repository.isVideoAllowed("video"))
        repository.removeVideo("video")
        assertFalse(repository.isVideoAllowed("video"))
        assertEquals(null, db.videoDao().getVideo("video"))
    }

    @Test
    fun `removing a single video leaves it in its whitelisted channel`() = runTest {
        db.channelDao().upsert(channel())
        db.videoDao().insertSynced(listOf(video(source = VideoSource.CHANNEL_SYNC, channelId = "channel")))
        repository.addVideo("video", VideoInfo("Title", "Channel", null))
        assertEquals(listOf("video"), repository.videoRows.first().map { it.id })
        repository.removeVideo("video")
        assertTrue(repository.videoRows.first().isEmpty())
        assertTrue(repository.isVideoAllowed("video"))
        repository.removeChannel("channel")
        assertFalse(repository.isVideoAllowed("video"))
    }

    @Test
    fun `a hidden channel leaves the latest videos but can still be watched`() = runTest {
        gitHub(WhitelistType.CHANNEL to "hidden", WhitelistType.CHANNEL to "shown")
        db.videoDao().upsert(video("a", VideoSource.CHANNEL_SYNC, "hidden").copy(publishedAt = 2))
        db.videoDao().upsert(video("b", VideoSource.CHANNEL_SYNC, "shown").copy(publishedAt = 1))
        db.videoDao().upsert(video("single"))
        suspend fun latest() = repository.latestVideos(10).first().map { it.videoId }.toSet()

        repository.setShownInLatest("hidden", false)
        assertEquals(setOf("b", "single"), latest())
        assertEquals(setOf("hidden"), repository.idsHiddenFromLatest.first())
        assertEquals(listOf("a"), repository.channelVideos("hidden", 10).first().map { it.videoId })
        assertTrue(repository.isVideoAllowed("a"))

        repository.setShownInLatest("hidden", true)
        assertEquals(setOf("a", "b", "single"), latest())
    }

    @Test
    fun `the whitelist page marks where each channel comes from`() = runTest {
        db.channelDao().upsert(channel("local", enabled = false))
        db.channelDao().upsert(channel("both"))
        gitHub(WhitelistType.CHANNEL to "both", WhitelistType.CHANNEL to "github")
        val rows = repository.channelRows.first().associateBy { it.id }
        assertEquals(setOf("local", "both", "github"), rows.keys)
        assertEquals(WhitelistRow("local", "Title", isLocal = true, isOnGitHub = false, isEnabled = false), rows["local"])
        assertEquals(WhitelistRow("both", "Title", isLocal = true, isOnGitHub = true, isEnabled = true), rows["both"])
        assertEquals(WhitelistRow("github", "github", isLocal = false, isOnGitHub = true, isEnabled = true), rows["github"])
    }

    private suspend fun favourites() = repository.favouriteVideos(100).first().map { it.videoId }

    @Test
    fun `favourites show the one added last first, and can be removed`() = runTest {
        listOf("a", "b", "c").forEach { db.videoDao().upsert(video(it)) }
        listOf("b", "c", "a").forEach { repository.setFavourite(it, true) }
        repository.setFavourite("b", true)
        assertEquals(listOf("a", "c", "b"), favourites())
        repository.setFavourite("c", false)
        assertEquals(listOf("a", "b"), favourites())
        assertEquals(setOf("a", "b"), repository.favouriteIds.first())
    }

    @Test
    fun `a favourite is hidden and blocked while its channel is off the whitelist`() = runTest {
        db.channelDao().upsert(channel())
        db.videoDao().insertSynced(listOf(video(source = VideoSource.CHANNEL_SYNC, channelId = "channel")))
        repository.setFavourite("video", true)
        repository.setChannelEnabled("channel", false)
        assertEquals(emptyList<String>(), favourites())
        assertFalse(repository.isVideoAllowed("video"))
        repository.setChannelEnabled("channel", true)
        assertEquals(listOf("video"), favourites())
    }

    private suspend fun recents() = repository.recentVideos.first().map { it.videoId }

    @Test
    fun `recents show the one watched last first, each only once`() = runTest {
        listOf("a", "b", "c").forEach { db.videoDao().upsert(video(it)) }
        listOf("a", "b", "c", "a").forEach { repository.addRecent(it) }
        assertEquals(listOf("a", "c", "b"), recents())
    }

    @Test
    fun `only the last 15 videos stay in recents`() = runTest {
        val ids = (1..20).map { "video$it" }
        ids.forEach { db.videoDao().upsert(video(it)) }
        ids.forEach { repository.addRecent(it) }
        assertEquals(ids.takeLast(15).reversed(), recents())
    }

    @Test
    fun `a recent video is hidden while its channel is off the whitelist`() = runTest {
        db.channelDao().upsert(channel())
        db.videoDao().insertSynced(listOf(video(source = VideoSource.CHANNEL_SYNC, channelId = "channel")))
        repository.addRecent("video")
        repository.setChannelEnabled("channel", false)
        assertEquals(emptyList<String>(), recents())
        repository.setChannelEnabled("channel", true)
        assertEquals(listOf("video"), recents())
    }
}
