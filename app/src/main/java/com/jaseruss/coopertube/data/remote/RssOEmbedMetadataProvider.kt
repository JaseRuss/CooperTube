package com.jaseruss.coopertube.data.remote

import android.text.Html
import java.io.IOException
import java.net.URLEncoder
import kotlinx.coroutines.delay
import org.json.JSONException
import org.json.JSONObject

/** Gets everything from YouTube's public RSS feed, oEmbed endpoint and channel pages, with no API key. */
class RssOEmbedMetadataProvider(private val http: HttpClient) : YouTubeMetadataProvider {

    override suspend fun getVideo(videoId: String): VideoInfo? =
        getEmbed("https://www.youtube.com/watch?v=$videoId")?.let(::parseVideo)

    // Asked for by this address, a Short comes back upright and any other video still comes back wide
    override suspend fun isShort(videoId: String): Boolean? =
        getEmbed("https://www.youtube.com/shorts/$videoId")?.let(::parseIsUpright)

    /** What YouTube says about embedding a page, or null if it can't be embedded. */
    private suspend fun getEmbed(pageUrl: String): String? {
        val url = "https://www.youtube.com/oembed?format=json&url=" + encode(pageUrl)
        repeat(MAX_TRIES) { attempt ->
            val response = http.get(url)
            when (response.code) {
                200 -> return response.body
                400, 401, 403, 404 -> return null
            }
            delay(RETRY_DELAY_MS shl attempt)
        }
        throw IOException("YouTube isn't answering title lookups right now")
    }

    override suspend fun getLatestVideos(channelId: String): List<FeedVideo> =
        AtomFeedParser.parse(http.getText("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"))
            .filter { it.channelId == channelId }

    override suspend fun getChannel(channelId: String): ChannelInfo? =
        getChannelPage("https://www.youtube.com/channel/$channelId")

    override suspend fun getChannelByHandle(handle: String): ChannelInfo? =
        getChannelPage("https://www.youtube.com/@" + encode(handle.removePrefix("@")))

    override suspend fun getPlaylistIds(channelId: String): List<String> =
        parsePlaylistIds(http.getText("https://www.youtube.com/channel/$channelId/playlists"))

    private suspend fun getChannelPage(url: String): ChannelInfo? {
        val response = http.get(url)
        if (response.code == 404) return null
        if (response.code != 200) throw IOException("YouTube answered with error ${response.code}")
        return parseChannel(response.body)
            ?: throw IOException("YouTube's channel page couldn't be read")
    }

    companion object {
        private const val MAX_TRIES = 4
        private const val RETRY_DELAY_MS = 1_000L

        private val CANONICAL_CHANNEL =
            Regex("<link rel=\"canonical\" href=\"https://www\\.youtube\\.com/channel/(UC[A-Za-z0-9_-]{22})\"")
        private val HANDLE_URL = Regex("\"vanityChannelUrl\":\"https?://www\\.youtube\\.com/([^\"]+)\"")
        private val PLAYLIST_ID = Regex("\"(PL(?:[A-Za-z0-9_-]{32}|[A-F0-9]{16}))\"")

        private val EMBED_TITLE = Regex(" title=\"([^\"]+)\"")

        /**
         * For some videos YouTube leaves out the title and the channel, and the title is only in the embed
         * code. Returns null if it isn't there either, so that one video can't stop a whole channel.
         */
        fun parseVideo(json: String): VideoInfo? = try {
            val video = JSONObject(json)
            val title = video.optString("title").ifBlank { null }
                ?: EMBED_TITLE.find(video.optString("html"))?.let { decode(it.groupValues[1]) }
            title?.let {
                VideoInfo(
                    title = it,
                    channelTitle = video.optString("author_name").ifBlank { null },
                    channelUrl = video.optString("author_url").ifBlank { null },
                )
            }
        } catch (e: JSONException) {
            throw IOException("YouTube sent a title that couldn't be read", e)
        }

        /** Null if the size is missing. */
        fun parseIsUpright(json: String): Boolean? = try {
            val video = JSONObject(json)
            val width = video.optInt("width")
            val height = video.optInt("height")
            if (width > 0 && height > 0) height > width else null
        } catch (e: JSONException) {
            throw IOException("YouTube sent a video size that couldn't be read", e)
        }

        fun parseChannel(html: String): ChannelInfo? {
            val id = CANONICAL_CHANNEL.find(html)?.groupValues?.get(1) ?: return null
            val title = metaTag(html, "og:title") ?: return null
            val path = HANDLE_URL.find(html)?.groupValues?.get(1) ?: "channel/$id"
            return ChannelInfo(id, title, metaTag(html, "og:image"), "https://www.youtube.com/$path")
        }

        fun parsePlaylistIds(html: String): List<String> =
            PLAYLIST_ID.findAll(html).map { it.groupValues[1] }.distinct().toList()

        private fun metaTag(html: String, name: String): String? =
            Regex("<meta property=\"$name\" content=\"([^\"]*)\"").find(html)
                ?.let { decode(it.groupValues[1]) }
                ?.ifBlank { null }

        private fun decode(html: String) = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString()

        private fun encode(text: String) = URLEncoder.encode(text, "UTF-8")
    }
}
