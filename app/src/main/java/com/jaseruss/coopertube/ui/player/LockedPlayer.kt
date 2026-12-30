package com.jaseruss.coopertube.ui.player

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.descendants
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlaybackRate
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlayerError
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlayerState
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

/** Runs YouTube's player for one video, and holds what the controls need to know about it. */
@Stable
class PlayerController(private val videoId: String) : AbstractYouTubePlayerListener() {
    private var player: YouTubePlayer? = null

    /** Stays false without internet. The player keeps trying and gets ready once it is back. */
    var isReady by mutableStateOf(false)
        private set
    var state by mutableStateOf(PlayerState.UNKNOWN)
        private set
    var error by mutableStateOf<PlayerError?>(null)
        private set
    var position by mutableFloatStateOf(0f)
        private set
    var duration by mutableFloatStateOf(0f)
        private set
    var rate by mutableStateOf(PlaybackRate.RATE_1)
        private set

    val isPlaying get() = state == PlayerState.PLAYING || state == PlayerState.BUFFERING

    fun togglePlay() {
        if (isPlaying) player?.pause() else player?.play()
    }

    fun seekTo(seconds: Float) {
        val target = seconds.coerceIn(0f, duration.coerceAtLeast(0f))
        position = target
        player?.seekTo(target)
    }

    fun replay() {
        seekTo(0f)
        player?.play()
    }

    fun changeRate(newRate: PlaybackRate) {
        rate = newRate
        player?.setPlaybackRate(newRate)
    }

    override fun onReady(youTubePlayer: YouTubePlayer) {
        player = youTubePlayer
        isReady = true
        youTubePlayer.loadVideo(videoId, 0f)
    }

    override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerState) {
        this.state = state
    }

    override fun onError(youTubePlayer: YouTubePlayer, error: PlayerError) {
        this.error = error
    }

    override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
        position = second
    }

    override fun onVideoDuration(youTubePlayer: YouTubePlayer, duration: Float) {
        this.duration = duration
    }
}

/**
 * YouTube's own player with every way out of it closed. Its controls are hidden, it can't be focused
 * or reached by screen readers, and it can't open other pages. The caller has to cover it with
 * something that takes all touches.
 */
@Composable
fun LockedPlayer(controller: PlayerController, usePlayerGuard: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val playerView = remember(controller) { createPlayerView(context, controller, usePlayerGuard) }

    DisposableEffect(playerView) {
        lifecycle.addObserver(playerView) // Pauses when the app goes to the background
        onDispose {
            lifecycle.removeObserver(playerView)
            playerView.release()
        }
    }
    AndroidView(factory = { playerView }, modifier = modifier)
}

private fun createPlayerView(context: Context, controller: PlayerController, usePlayerGuard: Boolean) =
    YouTubePlayerView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        keepScreenOn = true
        enableAutomaticInitialization = false
        val webView = descendants.filterIsInstance<WebView>().first()
        if (usePlayerGuard) PlayerGuard.install(webView)
        val options = IFramePlayerOptions.Builder(context).controls(0).rel(0).build()
        initialize(controller, true, options)
        webView.webViewClient = StayOnPageClient
        addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
            // The player turns captions on by itself, and its button for them is hidden. They can load
            // before or after the video starts, and the second callback tells when they have.
            override fun onStateChange(youTubePlayer: YouTubePlayer, state: PlayerState) {
                if (state == PlayerState.PLAYING) removeCaptions()
            }

            override fun onApiChange(youTubePlayer: YouTubePlayer) = removeCaptions()

            private fun removeCaptions() = webView.evaluateJavascript("player.unloadModule('captions')", null)
        })
    }

/** Without this, a link that opened inside the player would launch the YouTube app or a browser. */
private object StayOnPageClient : WebViewClient() {
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = request.isForMainFrame
}
