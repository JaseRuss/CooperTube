package com.jaseruss.coopertube.util

import com.jaseruss.coopertube.util.YouTubeLink.Channel
import com.jaseruss.coopertube.util.YouTubeLink.Handle
import com.jaseruss.coopertube.util.YouTubeLink.Video
import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeUrlParserTest {
    private val id = "dQw4w9WgXcQ"
    private val channel = "UCfpCQ89W9wjkHc8J_6eTbBg"

    private fun check(expected: YouTubeLink?, vararg inputs: String) =
        inputs.forEach { assertEquals("Input: $it", expected, YouTubeUrlParser.parse(it)) }

    @Test
    fun `reads watch links, with or without extra parameters`() = check(
        Video(id),
        "https://www.youtube.com/watch?v=$id",
        "https://www.youtube.com/watch?v=$id&t=42s",
        "https://www.youtube.com/watch?v=$id&list=PL123&index=2",
        "https://www.youtube.com/watch?v=$id&si=abc_123",
        "https://www.youtube.com/watch?list=PL123&v=$id",
        "https://www.youtube.com/watch?v=$id#t=10",
        "https://m.youtube.com/watch?v=$id",
        "https://music.youtube.com/watch?v=$id",
        "https://youtube.com/watch?v=$id",
        "http://www.youtube.com/watch?v=$id",
        "www.youtube.com/watch?v=$id",
        "HTTPS://WWW.YouTube.com/watch?v=$id",
        "  https://www.youtube.com/watch?v=$id\n",
    )

    @Test
    fun `reads short links, embeds and live links`() = check(
        Video(id),
        "https://youtu.be/$id",
        "https://youtu.be/$id?si=abc&t=5",
        "https://www.youtube.com/embed/$id",
        "https://www.youtube-nocookie.com/embed/$id?rel=0",
        "https://www.youtube.com/live/$id",
    )

    @Test
    fun `marks Shorts links as Shorts`() = check(
        Video(id, isShort = true),
        "https://www.youtube.com/shorts/$id",
        "https://youtube.com/shorts/$id?feature=share",
    )

    @Test
    fun `reads channel links`() = check(
        Channel(channel),
        "https://www.youtube.com/channel/$channel",
        "https://www.youtube.com/channel/$channel/videos",
    )

    @Test
    fun `reads handle links`() = check(
        Handle("@OutdoorBoys"),
        "https://www.youtube.com/@OutdoorBoys",
        "https://www.youtube.com/@OutdoorBoys/videos",
        "https://www.youtube.com/@OutdoorBoys/featured",
        "https://www.youtube.com/@OutdoorBoys?si=abc",
        "youtube.com/@OutdoorBoys",
        "@OutdoorBoys",
    )

    @Test
    fun `decodes handles with non-English letters`() =
        check(Handle("@Jörg"), "https://www.youtube.com/@J%C3%B6rg", "@Jörg")

    @Test
    fun `reads raw IDs`() {
        check(Video(id), id)
        check(Channel(channel), channel)
    }

    @Test
    fun `refuses other sites, including look-alikes`() = check(
        null,
        "https://vimeo.com/watch?v=$id",
        "https://youtube.com.example.org/watch?v=$id",
        "https://notyoutube.com/watch?v=$id",
        "https://youtube.com@example.org/watch?v=$id",
        "https://example.org/?u=https://www.youtube.com/watch?v=$id",
    )

    @Test
    fun `refuses links and text that name no video or channel`() = check(
        null,
        "",
        "   ",
        "hello",
        "@ab",
        "https://www.youtube.com",
        "https://www.youtube.com/",
        "https://www.youtube.com/watch",
        "https://www.youtube.com/watch?v=",
        "https://www.youtube.com/watch?v=tooshort",
        "https://www.youtube.com/watch?v=${id}extra",
        "https://www.youtube.com/playlist?list=PL123",
        "https://www.youtube.com/channel/notachannel",
        "https://www.youtube.com/@%",
        "https://youtu.be/",
    )
}
