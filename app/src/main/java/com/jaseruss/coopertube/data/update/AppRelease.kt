package com.jaseruss.coopertube.data.update

import org.json.JSONArray
import org.json.JSONObject

/** A version such as 0.2.10, compared number by number. */
data class AppVersion(private val numbers: List<Int>) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        for (i in 0 until maxOf(numbers.size, other.numbers.size)) {
            val difference = numbers.getOrElse(i) { 0 }.compareTo(other.numbers.getOrElse(i) { 0 })
            if (difference != 0) return difference
        }
        return 0
    }

    override fun toString() = numbers.joinToString(".")

    companion object {
        private val VERSION = Regex("v?([0-9]{1,6}(?:\\.[0-9]{1,6})*)")

        fun parse(text: String): AppVersion? =
            VERSION.matchEntire(text.trim())?.let { AppVersion(it.groupValues[1].split('.').map(String::toInt)) }
    }
}

data class AppRelease(val version: AppVersion, val apkUrl: String, val sha256: String?) {
    companion object {
        /** Finds the highest version in GitHub's list of releases. Prereleases count, drafts don't. */
        fun newest(json: String): AppRelease? {
            val releases = JSONArray(json)
            return (0 until releases.length())
                .mapNotNull { read(releases.getJSONObject(it)) }
                .maxByOrNull { it.version }
        }

        private fun read(release: JSONObject): AppRelease? {
            if (release.optBoolean("draft")) return null
            val version = AppVersion.parse(release.optString("tag_name")) ?: return null
            val assets = release.optJSONArray("assets") ?: return null
            val apk = (0 until assets.length()).map(assets::getJSONObject)
                .firstOrNull { it.optString("name").endsWith(".apk") } ?: return null
            val sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
            return AppRelease(version, apk.getString("browser_download_url"), sha256)
        }
    }
}
