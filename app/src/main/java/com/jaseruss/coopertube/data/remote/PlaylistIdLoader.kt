package com.jaseruss.coopertube.data.remote

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import android.webkit.WebView
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/** [isComplete] is false if YouTube didn't answer in time, so the list may not really be empty. */
data class PlaylistIds(val videoIds: List<String>, val isComplete: Boolean)

/** Lists the videos in YouTube playlists without an API key. YouTube gives at most 200 for each. */
interface PlaylistIdLoader {
    suspend fun load(playlistIds: List<String>): Map<String, PlaylistIds>
}

/** Asks YouTube's own embedded player, in a web page that is never shown and never plays anything. */
class WebViewPlaylistIdLoader(context: Context) : PlaylistIdLoader {
    private val appContext = context.applicationContext

    override suspend fun load(playlistIds: List<String>): Map<String, PlaylistIds> =
        withContext(Dispatchers.Main) {
            val webView = createWebView()
            try {
                webView.runScript("start(${JSONArray(playlistIds)})", waitFor = "typeof start === 'function'")
                // Four playlists load at a time, and the page gives up on each after 30 seconds
                val timeoutMs = 30_000L * (playlistIds.size / 4 + 2)
                withTimeoutOrNull(timeoutMs) {
                    while (webView.evaluate("Object.keys(results).length").toInt() < playlistIds.size) {
                        delay(POLL_MS)
                    }
                } ?: throw IOException("YouTube's player didn't load")
                parse(webView.evaluate("results"))
            } finally {
                webView.destroy()
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() = WebView(appContext).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        // It is never on screen, but YouTube's player needs a page with a real size
        val width = View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY)
        val height = View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY)
        measure(width, height)
        layout(0, 0, 1280, 800)
        val page = appContext.assets.open("playlist_loader.html").bufferedReader().use { it.readText() }
        // YouTube refuses to embed unless the page says which app it belongs to
        loadDataWithBaseURL("https://${appContext.packageName}", page, "text/html", "utf-8", null)
    }

    private suspend fun WebView.runScript(script: String, waitFor: String) {
        withTimeoutOrNull(PAGE_TIMEOUT_MS) {
            while (evaluate(waitFor) != "true") delay(POLL_MS)
        } ?: throw IOException("YouTube's player page didn't open")
        evaluate(script)
    }

    private suspend fun WebView.evaluate(script: String): String =
        suspendCancellableCoroutine { continuation ->
            evaluateJavascript(script) { if (continuation.isActive) continuation.resume(it) }
        }

    companion object {
        private const val POLL_MS = 300L
        private const val PAGE_TIMEOUT_MS = 15_000L

        fun parse(json: String): Map<String, PlaylistIds> {
            val results = JSONObject(json)
            return results.keys().asSequence().associateWith { playlistId ->
                val result = results.getJSONObject(playlistId)
                val ids = result.getJSONArray("ids")
                PlaylistIds(
                    videoIds = List(ids.length()) { ids.getString(it) },
                    isComplete = result.getString("status") != "timeout",
                )
            }
        }
    }
}
