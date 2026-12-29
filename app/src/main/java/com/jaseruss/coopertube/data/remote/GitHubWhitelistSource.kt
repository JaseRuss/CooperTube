package com.jaseruss.coopertube.data.remote

import com.jaseruss.coopertube.data.local.GitHubWhitelistEntry
import com.jaseruss.coopertube.data.local.WhitelistType
import com.jaseruss.coopertube.util.YouTubeLink
import com.jaseruss.coopertube.util.YouTubeUrlParser
import org.json.JSONException
import org.json.JSONObject

class WhitelistFormatException(message: String) : Exception(message)

class GitHubWhitelistSource(private val http: HttpClient) {

    suspend fun fetch(url: String): List<GitHubWhitelistEntry> = parse(http.getText(url))

    companion object {
        /** Refuses the whole file if any entry is wrong, so a typo can't quietly drop a channel. */
        fun parse(text: String): List<GitHubWhitelistEntry> {
            val json = try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw WhitelistFormatException("whitelist.json isn't valid JSON: ${e.message}")
            }
            return read(json, "channels", WhitelistType.CHANNEL) + read(json, "videos", WhitelistType.VIDEO)
        }

        private fun read(json: JSONObject, name: String, type: WhitelistType): List<GitHubWhitelistEntry> {
            if (!json.has(name)) return emptyList()
            val array = json.optJSONArray(name)
                ?: throw WhitelistFormatException("\"$name\" in whitelist.json has to be a list")
            return List(array.length()) { index ->
                val entry = array.optJSONObject(index)
                val id = entry?.optString("id").orEmpty().trim()
                val link = YouTubeUrlParser.parse(id)
                val isValid = when (type) {
                    WhitelistType.CHANNEL -> link == YouTubeLink.Channel(id)
                    WhitelistType.VIDEO -> link == YouTubeLink.Video(id)
                }
                if (!isValid) {
                    throw WhitelistFormatException(
                        "Entry ${index + 1} under \"$name\" in whitelist.json has a wrong ID: \"$id\"",
                    )
                }
                GitHubWhitelistEntry(type, id, entry?.optString("title")?.ifBlank { null })
            }.distinctBy { it.youtubeId }
        }
    }
}
