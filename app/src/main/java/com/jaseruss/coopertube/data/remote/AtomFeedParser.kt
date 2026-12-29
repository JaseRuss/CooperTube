package com.jaseruss.coopertube.data.remote

import android.util.Xml
import java.io.IOException
import java.io.StringReader
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

data class FeedVideo(
    val videoId: String,
    val channelId: String,
    val title: String,
    val channelTitle: String?,
    val publishedAt: Long?,
)

/** Reads a channel's RSS feed, which lists its latest 15 videos. */
object AtomFeedParser {

    fun parse(xml: String): List<FeedVideo> = try {
        read(xml)
    } catch (e: XmlPullParserException) {
        throw IOException("YouTube sent a feed that couldn't be read", e)
    }

    private fun read(xml: String): List<FeedVideo> {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        val videos = mutableListOf<FeedVideo>()
        var isFeed = false
        var values: MutableMap<String, String>? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when {
                    parser.name == "feed" -> isFeed = true
                    parser.name == "entry" -> values = mutableMapOf()
                    parser.name in FIELDS -> {
                        val name = parser.name
                        // media:title repeats the title later in the entry, so the first one wins
                        val text = parser.nextText()
                        values?.putIfAbsent(name, text)
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == "entry") {
                    values?.let(::toVideo)?.let(videos::add)
                    values = null
                }
            }
        }
        // A page that isn't a feed, or one cut off halfway, must not look like a channel with no videos
        if (!isFeed || values != null) throw IOException("YouTube sent an incomplete feed")
        return videos
    }

    private fun toVideo(values: Map<String, String>): FeedVideo? {
        return FeedVideo(
            videoId = values["videoId"] ?: return null,
            channelId = values["channelId"] ?: return null,
            title = values["title"] ?: return null,
            channelTitle = values["name"],
            publishedAt = values["published"]?.let(::parseTime),
        )
    }

    private fun parseTime(text: String): Long? = try {
        OffsetDateTime.parse(text).toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
        null
    }

    private val FIELDS = setOf("videoId", "channelId", "title", "name", "published")
}
