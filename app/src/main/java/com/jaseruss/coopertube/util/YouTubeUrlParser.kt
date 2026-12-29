package com.jaseruss.coopertube.util

import java.net.URLDecoder

sealed interface YouTubeLink {
    data class Video(val videoId: String, val isShort: Boolean = false) : YouTubeLink
    data class Channel(val channelId: String) : YouTubeLink

    /** A handle including its @. It has to be looked up to get the channel ID. */
    data class Handle(val handle: String) : YouTubeLink
}

object YouTubeUrlParser {
    private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
    private val CHANNEL_ID = Regex("UC[A-Za-z0-9_-]{22}")
    private val HANDLE = Regex("@[\\p{L}\\p{M}\\p{N}_.\\-·]{3,30}")
    private val SCHEME = Regex("^https?://", RegexOption.IGNORE_CASE)

    private val YOUTUBE_HOSTS = setOf(
        "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com",
        "youtube-nocookie.com", "www.youtube-nocookie.com",
    )
    private val SHORT_HOSTS = setOf("youtu.be", "www.youtu.be")
    private val VIDEO_PATHS = setOf("shorts", "embed", "live", "v")

    /** Reads a YouTube link, @handle or raw ID. Returns null for anything else. */
    fun parse(input: String): YouTubeLink? {
        val text = input.trim()
        return when {
            CHANNEL_ID.matches(text) -> YouTubeLink.Channel(text)
            VIDEO_ID.matches(text) -> YouTubeLink.Video(text)
            HANDLE.matches(text) -> YouTubeLink.Handle(text)
            else -> parseUrl(text)
        }
    }

    private fun parseUrl(text: String): YouTubeLink? {
        val address = text.replaceFirst(SCHEME, "").substringBefore('#')
        // The whole host has to match, so look-alikes such as youtube.com.example.org are refused
        val host = address.substringBefore('?').substringBefore('/').lowercase()
        val path = address.substringBefore('?').substringAfter('/', "")
            .split('/').filter { it.isNotEmpty() }
        val query = address.substringAfter('?', "")

        return when (host) {
            in SHORT_HOSTS -> video(path.firstOrNull())
            in YOUTUBE_HOSTS -> parseYouTubePath(path, query)
            else -> null
        }
    }

    private fun parseYouTubePath(path: List<String>, query: String): YouTubeLink? {
        val first = path.firstOrNull() ?: return null
        val second = path.getOrNull(1)
        return when {
            first == "watch" -> video(queryValue(query, "v"))
            first in VIDEO_PATHS -> video(second, isShort = first == "shorts")
            first == "channel" -> second?.takeIf(CHANNEL_ID::matches)?.let(YouTubeLink::Channel)
            else -> decode(first)?.takeIf(HANDLE::matches)?.let(YouTubeLink::Handle)
        }
    }

    private fun video(id: String?, isShort: Boolean = false): YouTubeLink? =
        id?.takeIf(VIDEO_ID::matches)?.let { YouTubeLink.Video(it, isShort) }

    private fun queryValue(query: String, name: String): String? =
        query.split('&').firstOrNull { it.startsWith("$name=") }?.substringAfter('=')

    private fun decode(text: String): String? =
        try {
            URLDecoder.decode(text, "UTF-8")
        } catch (_: IllegalArgumentException) {
            null
        }
}
