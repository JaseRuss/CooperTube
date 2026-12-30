package com.jaseruss.coopertube.ui.player

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

/** Puts player_guard.js into YouTube's part of the page, where it keeps the player to the video itself. */
object PlayerGuard {
    private val YOUTUBE = setOf("https://www.youtube.com", "https://www.youtube-nocookie.com")

    /** Has to be called before the player's page loads. Does nothing if the device's WebView is too old for it. */
    fun install(webView: WebView) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val script = webView.context.assets.open("player_guard.js").bufferedReader().use { it.readText() }
        WebViewCompat.addDocumentStartJavaScript(webView, script, YOUTUBE)
    }
}
