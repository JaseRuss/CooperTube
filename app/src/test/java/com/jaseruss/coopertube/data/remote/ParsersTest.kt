package com.jaseruss.coopertube.data.remote

import com.jaseruss.coopertube.data.local.GitHubWhitelistEntry
import com.jaseruss.coopertube.data.local.WhitelistType
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ParsersTest {
    private val channelId = "UCfpCQ89W9wjkHc8J_6eTbBg"
    private val videoId = "dQw4w9WgXcQ"

    // whitelist.json

    @Test
    fun `reads channels and videos from whitelist json`() {
        val entries = GitHubWhitelistSource.parse(
            """{"channels": [{"id": "$channelId", "title": "Outdoor Boys"}], "videos": [{"id": "$videoId"}]}""",
        )
        assertEquals(
            listOf(
                GitHubWhitelistEntry(WhitelistType.CHANNEL, channelId, "Outdoor Boys"),
                GitHubWhitelistEntry(WhitelistType.VIDEO, videoId, null),
            ),
            entries,
        )
    }

    @Test
    fun `an empty whitelist json is valid`() {
        assertTrue(GitHubWhitelistSource.parse("""{"channels": [], "videos": []}""").isEmpty())
        assertTrue(GitHubWhitelistSource.parse("{}").isEmpty())
    }

    @Test
    fun `refuses a whitelist json with any mistake in it`() {
        listOf(
            "not json",
            """{"channels": "$channelId"}""",
            """{"channels": ["$channelId"]}""",
            """{"channels": [{"title": "No ID"}]}""",
            """{"channels": [{"id": "@OutdoorBoys"}]}""",
            """{"channels": [{"id": "$videoId"}]}""",
            """{"videos": [{"id": "$channelId"}]}""",
            """{"videos": [{"id": "https://youtu.be/$videoId"}]}""",
        ).forEach { text ->
            assertThrows(text, WhitelistFormatException::class.java) { GitHubWhitelistSource.parse(text) }
        }
    }

    // RSS feed

    @Test
    fun `reads videos from a feed`() {
        val videos = AtomFeedParser.parse(
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/" xmlns="http://www.w3.org/2005/Atom">
             <yt:channelId>fpCQ89W9wjkHc8J_6eTbBg</yt:channelId>
             <title>Outdoor Boys</title>
             <published>2015-05-04T00:00:00+00:00</published>
             <entry>
              <id>yt:video:$videoId</id>
              <yt:videoId>$videoId</yt:videoId>
              <yt:channelId>$channelId</yt:channelId>
              <title>Fire &amp; ice</title>
              <author><name>Outdoor Boys</name></author>
              <published>2025-11-22T12:01:14+00:00</published>
              <media:group><media:title>Another title</media:title></media:group>
             </entry>
            </feed>
            """.trimIndent(),
        )
        assertEquals(
            listOf(FeedVideo(videoId, channelId, "Fire & ice", "Outdoor Boys", 1763812874000)),
            videos,
        )
    }

    @Test
    fun `a broken feed is an error, not an empty channel`() {
        listOf("<feed><entry>", "<html></html>", "nonsense").forEach { text ->
            assertThrows(text, IOException::class.java) { AtomFeedParser.parse(text) }
        }
    }

    // Channel pages and titles

    @Test
    fun `reads a channel page`() {
        val html = """
            <link rel="canonical" href="https://www.youtube.com/channel/$channelId">
            <meta property="og:title" content="Tom &amp; Boys"><meta property="og:image" content="https://img/a.jpg">
            <script>{"vanityChannelUrl":"http://www.youtube.com/@OutdoorBoys"}</script>
        """
        assertEquals(
            ChannelInfo(channelId, "Tom & Boys", "https://img/a.jpg", "https://www.youtube.com/@OutdoorBoys"),
            RssOEmbedMetadataProvider.parseChannel(html),
        )
    }

    @Test
    fun `a page without a channel gives nothing`() {
        assertNull(RssOEmbedMetadataProvider.parseChannel("<html><title>Before you continue</title></html>"))
    }

    @Test
    fun `finds a channel's playlists and ignores look-alike text`() {
        val html = """
            "PLkahZjV5wKe8VBzJn5wfJ7Avf_nr6Pt2N" "PL772556F1EFC4D01C" "PLkahZjV5wKe8VBzJn5wfJ7Avf_nr6Pt2N"
            "PLAYER_CONTEXT_CONFIG_ID_KEVLAR_CHANNEL_TRAILER" "UUfpCQ89W9wjkHc8J_6eTbBg"
        """
        assertEquals(
            listOf("PLkahZjV5wKe8VBzJn5wfJ7Avf_nr6Pt2N", "PL772556F1EFC4D01C"),
            RssOEmbedMetadataProvider.parsePlaylistIds(html),
        )
    }

    @Test
    fun `reads the results from the playlist page`() {
        val results = WebViewPlaylistIdLoader.parse(
            """{"UU1": {"status": "ok", "ids": ["a", "b"]}, "UU2": {"status": "empty", "ids": []}, "UU3": {"status": "timeout", "ids": []}}""",
        )
        assertEquals(PlaylistIds(listOf("a", "b"), isComplete = true), results["UU1"])
        assertEquals(PlaylistIds(emptyList(), isComplete = true), results["UU2"])
        assertEquals(PlaylistIds(emptyList(), isComplete = false), results["UU3"])
    }

    @Test
    fun `finds the title in the embed code when YouTube leaves it out`() {
        val json = """{"type":"video","html":"\u003ciframe width=\u0022200\u0022 src=\u0022https://www.youtube.com/embed/x\u0022 """ +
            """title=\u0022Camp \u0026amp; Reactions\u0022\u003e\u003c/iframe\u003e"}"""
        val video = RssOEmbedMetadataProvider.parseVideo(json)
        assertEquals("Camp & Reactions", video?.title)
        assertNull(video?.channelUrl)
        assertNull(RssOEmbedMetadataProvider.parseVideo("""{"type":"video"}"""))
    }

    @Test
    fun `a Short is told apart by its upright shape`() {
        assertEquals(true, RssOEmbedMetadataProvider.parseIsUpright("""{"height":200,"width":113}"""))
        assertEquals(false, RssOEmbedMetadataProvider.parseIsUpright("""{"height":113,"width":200}"""))
        assertNull(RssOEmbedMetadataProvider.parseIsUpright("""{"type":"video"}"""))
    }
}
