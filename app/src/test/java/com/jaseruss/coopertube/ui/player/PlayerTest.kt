package com.jaseruss.coopertube.ui.player

import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.data.local.VideoSource
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTest {
    private fun videos(vararg ids: String) =
        ids.map { PlayableVideo(it, null, it, null, null, null, 0, VideoSource.CHANNEL_SYNC) }

    private fun more(videoId: String, vararg ids: String) =
        PlayerViewModel.moreAfter(videoId, videos(*ids)).map { it.videoId }

    @Test
    fun `the next video follows this one, then the list starts again`() {
        assertEquals(listOf("c", "d", "a"), more("b", "a", "b", "c", "d"))
        assertEquals(listOf("a", "b"), more("c", "a", "b", "c"))
        assertEquals(emptyList<String>(), more("a", "a"))
        assertEquals(listOf("a", "b"), more("elsewhere", "a", "b"))
    }

    @Test
    fun `times are shown with hours only when needed`() {
        assertEquals("00:00", formatTime(0f))
        assertEquals("09:05", formatTime(545.9f))
        assertEquals("1:01:01", formatTime(3661f))
    }
}
