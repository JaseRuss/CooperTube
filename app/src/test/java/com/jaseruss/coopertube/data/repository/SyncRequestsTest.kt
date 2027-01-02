package com.jaseruss.coopertube.data.repository

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jaseruss.coopertube.InMemoryPreferences
import com.jaseruss.coopertube.data.local.AppDatabase
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.data.local.WhitelistedChannel
import com.jaseruss.coopertube.data.remote.GitHubWhitelistSource
import com.jaseruss.coopertube.data.remote.HttpClient
import com.jaseruss.coopertube.data.remote.PlaylistIdLoader
import com.jaseruss.coopertube.data.remote.PlaylistIds
import com.jaseruss.coopertube.data.remote.RssOEmbedMetadataProvider
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Counts the requests the app's real networking code makes to a stand-in for YouTube. Nothing goes online. */
@RunWith(RobolectricTestRunner::class)
class SyncRequestsTest {
    private val channels = List(5) { "UC" + "$it".repeat(22) }
    private val videosPerChannel = 600
    private val day = 24 * 60 * 60 * 1_000L
    private var time = day

    private val requests = AtomicInteger()
    /** The stand-in answers this many requests, then refuses the rest with a 503. */
    @Volatile private var limit = Int.MAX_VALUE

    private val standIn = Interceptor { chain ->
        val url = chain.request().url
        val isRefused = requests.incrementAndGet() > limit
        val channel = channels.firstOrNull { it in url.encodedPath || it == url.queryParameter("channel_id") }
        val body = when {
            isRefused -> ""
            url.encodedPath == "/oembed" -> {
                val owner = url.queryParameter("url")!!.substringAfter("v=").first()
                """{"title": "A video", "author_name": "C", "author_url": "https://www.youtube.com/@channel$owner"}"""
            }
            url.encodedPath == "/feeds/videos.xml" -> feed(channel!!)
            url.encodedPath.endsWith("/playlists") -> ""
            else -> """<link rel="canonical" href="https://www.youtube.com/channel/$channel">""" +
                """<meta property="og:title" content="Channel">""" +
                """"vanityChannelUrl":"http://www.youtube.com/@channel${channel!!.last()}""""
        }
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
            .code(if (isRefused) 503 else 200).message("")
            .body(body.toResponseBody("text/plain".toMediaType())).build()
    }

    private val playlists = object : PlaylistIdLoader {
        override suspend fun load(playlistIds: List<String>) = playlistIds.associateWith {
            val ids = if (it.startsWith("UULF")) List(videosPerChannel) { n -> videoId(it.last(), n) } else
                List(15) { n -> videoId(it.last(), n) }
            PlaylistIds(ids, isComplete = true)
        }
    }

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    private fun videoId(channel: Char, number: Int) = channel + number.toString().padStart(10, '0')

    private fun feed(channel: String) =
        """<feed xmlns="http://www.w3.org/2005/Atom" xmlns:yt="http://www.youtube.com/xml/schemas/2015">""" +
            List(15) {
                "<entry><yt:videoId>${videoId(channel.last(), it)}</yt:videoId><yt:channelId>$channel</yt:channelId>" +
                    "<title>A video</title><author><name>C</name></author>" +
                    "<published>2026-12-01T10:00:00+00:00</published></entry>"
            }.joinToString("") + "</feed>"

    private suspend fun TestScope.manager(channelCount: Int): SyncManager {
        channels.take(channelCount).forEach {
            db.channelDao().upsert(WhitelistedChannel(it, null, "Channel", null, addedAt = 1))
        }
        val http = HttpClient(OkHttpClient.Builder().addInterceptor(standIn))
        val metadata = RssOEmbedMetadataProvider(http)
        val settings = SettingsDataStore(InMemoryPreferences()).apply { setGithubWhitelistUrl(null) }
        return SyncManager(
            backgroundScope, settings, GitHubWhitelistSource(http), db.gitHubWhitelistDao(), db.videoDao(), metadata,
            WhitelistRepository(
                db.channelDao(), db.videoDao(), db.gitHubWhitelistDao(), db.favouriteDao(), db.recentDao(),
            ),
            ChannelSyncer(metadata, playlists, db.channelDao(), db.videoDao(), now = { time }),
        )
    }

    /** Runs one sync to the end and returns how many requests it made. */
    private suspend fun SyncManager.count(): Int {
        requests.set(0)
        sync()
        status.first { it.activity != null }
        status.first { it.activity == null }
        return requests.get()
    }

    @Test
    fun `a synced channel makes no requests for a day, then one`() = runTest {
        val manager = manager(channelCount = 5)
        val first = manager.count()
        println("SIM first sync, 5 channels of $videosPerChannel videos: $first requests")
        // The feed, the channel page, the playlists page and a title for each video the feed didn't have
        assertEquals(5 * (3 + videosPerChannel - 15), first)
        val sameDay = List(10) { manager.count() }
        println("SIM next 10 syncs on the same day: $sameDay")
        assertEquals(List(10) { 0 }, sameDay)
        time += day
        val nextDay = manager.count()
        println("SIM first sync a day later: $nextDay")
        assertEquals(5, nextDay)
    }

    @Test
    fun `a refused channel reports the problem, is tried again and carries on where it stopped`() = runTest {
        val manager = manager(channelCount = 1)
        limit = 300
        val first = manager.count()
        val saved = db.videoDao().getIdsForChannel(channels[0]).size
        println("SIM refused after 300: $first requests, $saved videos saved, ${manager.status.value.channelErrors}")
        assertTrue(manager.status.value.channelErrors.isNotEmpty())
        assertTrue(saved in 15 until videosPerChannel)

        limit = 0
        val stillRefused = manager.count()
        println("SIM while still refused: $stillRefused requests, ${manager.status.value.channelErrors}")

        limit = Int.MAX_VALUE
        val resumed = manager.count()
        println("SIM once allowed again: $resumed requests")
        assertEquals(3 + videosPerChannel - saved, resumed)
        assertEquals(videosPerChannel, db.videoDao().getIdsForChannel(channels[0]).size)
        assertEquals(0, manager.count())
    }
}
