package com.jaseruss.coopertube.ui.player

import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.ui.components.FavouriteButton
import com.jaseruss.coopertube.ui.components.VideoRow
import com.jaseruss.coopertube.ui.components.thumbnailUrl
import com.jaseruss.coopertube.ui.kid.LocalKidTheme
import com.jaseruss.coopertube.ui.kid.Scene
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlaybackRate
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlayerError
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants.PlayerState
import kotlinx.coroutines.delay

@Composable
fun PlayerScreen(
    videoId: String,
    viewModel: PlayerViewModel,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onPlay: (videoId: String) -> Unit,
    onBack: () -> Unit,
) {
    val page by viewModel.page.collectAsStateWithLifecycle()
    val isFavourite by viewModel.isFavourite.collectAsStateWithLifecycle()
    val isShort by viewModel.isShort.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize()) {
        // Still, so that it takes neither attention nor power from the video
        if (!isFullscreen) Scene(LocalKidTheme.current, Modifier.fillMaxSize(), isMoving = false)
        when (val current = page) {
            PlayerPage.Checking -> Unit
            PlayerPage.Blocked -> Message(stringResource(R.string.player_blocked), onBack)
            is PlayerPage.Allowed -> AllowedVideo(
                videoId, current, isShort, isFullscreen, onFullscreenChange, viewModel::onWatched, onPlay, onBack,
            ) {
                VideoHeading(current.video, isFavourite, viewModel::setFavourite)
            }
        }
    }
}

@Composable
private fun AllowedVideo(
    videoId: String,
    page: PlayerPage.Allowed,
    isShort: Boolean?,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onWatched: () -> Unit,
    onPlay: (videoId: String) -> Unit,
    onBack: () -> Unit,
    heading: @Composable () -> Unit,
) {
    val controller = remember(videoId) { PlayerController(videoId) }
    // True once full screen was turned on or off during this video. From then on it is the viewer's choice.
    var isFullscreenSettled by rememberSaveable { mutableStateOf(false) }
    fun setFullscreen(on: Boolean) {
        isFullscreenSettled = true
        onFullscreenChange(on)
    }
    BackHandler(enabled = isFullscreen) { setFullscreen(false) }

    val isUnderWay by remember(controller) {
        derivedStateOf { isUnderWay(controller.position, controller.duration) }
    }
    LaunchedEffect(isShort, isUnderWay) {
        when {
            isFullscreenSettled || isShort == null -> Unit
            // The video before this one may have left full screen on, but a Short is upright
            isShort -> setFullscreen(false)
            isUnderWay -> setFullscreen(true)
        }
    }
    LaunchedEffect(controller.state) {
        if (controller.state == PlayerState.PLAYING) onWatched()
    }

    val insets = if (isFullscreen) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
    // The player keeps the same place in the tree in every layout, so turning the tablet or going
    // full screen doesn't restart the video.
    BoxWithConstraints(Modifier.fillMaxSize().then(insets)) {
        val isWide = maxWidth > maxHeight && maxWidth >= 600.dp
        val playerWidth = if (isWide) maxWidth * 0.66f else maxWidth
        val playerHeight = playerWidth * 9f / 16f

        Column(
            Modifier
                .width(if (isFullscreen) maxWidth else playerWidth)
                .then(if (isFullscreen) Modifier.fillMaxHeight() else Modifier),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .then(if (isFullscreen) Modifier.fillMaxHeight() else Modifier.aspectRatio(16f / 9f))
                    .background(Color.Black),
            ) {
                LockedPlayer(controller, page.usePlayerGuard, Modifier.fillMaxSize())
                PlayerOverlay(
                    videoId = videoId,
                    title = page.video?.title.orEmpty(),
                    controller = controller,
                    next = page.more.firstOrNull(),
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = { setFullscreen(!isFullscreen) },
                    onPlay = onPlay,
                    onBack = { if (isFullscreen) setFullscreen(false) else onBack() },
                )
            }
            if (!isFullscreen && isWide) heading()
        }
        if (!isFullscreen) {
            MoreVideos(
                videos = page.more,
                heading = heading.takeIf { !isWide },
                onPlay = onPlay,
                modifier = if (isWide) {
                    Modifier.padding(start = playerWidth)
                } else {
                    Modifier.padding(top = playerHeight)
                },
            )
        }
    }
}

@Composable
private fun VideoHeading(video: PlayableVideo?, isFavourite: Boolean, onSetFavourite: (Boolean) -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.padding(8.dp),
    ) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    video?.title ?: stringResource(R.string.video_untitled),
                    style = MaterialTheme.typography.titleLarge,
                )
                video?.channelTitle?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FavouriteButton(isFavourite, onSetFavourite)
        }
    }
}

@Composable
private fun MoreVideos(
    videos: List<PlayableVideo>,
    heading: (@Composable () -> Unit)?,
    onPlay: (videoId: String) -> Unit,
    modifier: Modifier,
) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (heading != null) item { heading() }
        if (videos.isNotEmpty()) item {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primary) {
                Text(
                    stringResource(R.string.player_more),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
        items(videos, key = { it.videoId }) { video ->
            VideoRow(video, onClick = { onPlay(video.videoId) })
        }
    }
}

/** Covers the whole player and takes every touch, so nothing inside YouTube's page can be tapped. */
@Composable
private fun PlayerOverlay(
    videoId: String,
    title: String,
    controller: PlayerController,
    next: PlayableVideo?,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onPlay: (videoId: String) -> Unit,
    onBack: () -> Unit,
) {
    var showControls by remember { mutableStateOf(true) }
    var touches by remember { mutableStateOf(0) }
    // Dragging the slider or choosing a speed can take a while, and the controls have to stay for it
    var isBusy by remember { mutableStateOf(false) }
    LaunchedEffect(showControls, controller.isPlaying, touches, isBusy) {
        if (showControls && controller.isPlaying && !isBusy) {
            delay(CONTROLS_VISIBLE_MS)
            showControls = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { showControls = !showControls } },
    ) {
        val error = controller.error
        when {
            error != null -> Cover(videoId) {
                Text(errorText(error), color = Color.White, textAlign = TextAlign.Center)
                EndButtons(controller = null, next, onPlay)
            }
            !controller.isReady -> Cover(videoId) { WaitingForPlayer() }
            controller.state == PlayerState.ENDED -> Cover(videoId) {
                if (next != null) NextCountdown { onPlay(next.videoId) }
                EndButtons(controller, next, onPlay)
            }
            // YouTube shows its own suggestions over a paused video, so those get covered too
            controller.state == PlayerState.PAUSED -> Cover(videoId) {}
            !controller.isPlaying || controller.state == PlayerState.BUFFERING ->
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
        }

        val isFinished = error != null || controller.state == PlayerState.ENDED
        if (showControls || !controller.isPlaying) {
            TopControls(title, onBack, Modifier.align(Alignment.TopStart))
            if (!isFinished && controller.isReady) {
                CentreControls(controller, { touches++ }, Modifier.align(Alignment.Center))
                BottomControls(
                    controller, isFullscreen, onToggleFullscreen, { isBusy = it },
                    Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun Cover(videoId: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        AsyncImage(
            model = thumbnailUrl(videoId),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.35f,
            modifier = Modifier.fillMaxSize(),
        )
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
private fun WaitingForPlayer() {
    var isSlow by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SLOW_START_MS)
        isSlow = true
    }
    CircularProgressIndicator(color = Color.White)
    if (isSlow) Text(stringResource(R.string.player_waiting), color = Color.White, textAlign = TextAlign.Center)
}

/** Gives time to watch the video again or leave before the next one starts. */
@Composable
private fun NextCountdown(onDone: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var secondsLeft by remember { mutableIntStateOf(NEXT_VIDEO_DELAY_S) }
    LaunchedEffect(lifecycle) {
        // Waits while the app is in the background, where the next video would play unseen
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            secondsLeft = NEXT_VIDEO_DELAY_S
            while (secondsLeft > 0) {
                delay(1_000)
                secondsLeft--
            }
            onDone()
        }
    }
    Text(
        stringResource(R.string.player_next_in, secondsLeft),
        color = Color.White,
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun EndButtons(controller: PlayerController?, next: PlayableVideo?, onPlay: (videoId: String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (controller != null) {
            OutlinedButton(onClick = controller::replay) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                Text(stringResource(R.string.player_replay), color = Color.White)
            }
        }
        if (next != null) {
            Button(onClick = { onPlay(next.videoId) }) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.player_next))
            }
        }
    }
}

@Composable
private fun TopControls(title: String, onBack: () -> Unit, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().background(SCRIM).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Color.White)
        }
        Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun CentreControls(controller: PlayerController, onTouch: () -> Unit, modifier: Modifier) {
    Row(
        modifier.background(SCRIM, MaterialTheme.shapes.extraLarge).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { onTouch(); controller.seekTo(controller.position - 10) }) {
            Text(stringResource(R.string.player_back_10), color = Color.White)
        }
        IconButton(onClick = { onTouch(); controller.togglePlay() }, Modifier.size(72.dp)) {
            if (controller.isPlaying) {
                Icon(
                    painterResource(R.drawable.ic_pause), stringResource(R.string.player_pause),
                    Modifier.size(48.dp), tint = Color.White,
                )
            } else {
                Icon(
                    Icons.Default.PlayArrow, stringResource(R.string.player_play),
                    Modifier.size(48.dp), tint = Color.White,
                )
            }
        }
        TextButton(onClick = { onTouch(); controller.seekTo(controller.position + 10) }) {
            Text(stringResource(R.string.player_forward_10), color = Color.White)
        }
    }
}

@Composable
private fun BottomControls(
    controller: PlayerController,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBusyChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    // While dragging, the slider follows the finger instead of the video
    var dragged by remember { mutableStateOf<Float?>(null) }
    val position = dragged ?: controller.position

    Row(
        modifier.fillMaxWidth().background(SCRIM).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(formatTime(position), color = Color.White, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = position.coerceIn(0f, controller.duration.coerceAtLeast(1f)),
            onValueChange = { onBusyChange(true); dragged = it },
            onValueChangeFinished = {
                dragged?.let(controller::seekTo)
                dragged = null
                onBusyChange(false)
            },
            valueRange = 0f..controller.duration.coerceAtLeast(1f),
            modifier = Modifier.weight(1f),
        )
        Text(formatTime(controller.duration), color = Color.White, style = MaterialTheme.typography.labelMedium)
        SpeedMenu(controller, onBusyChange)
        IconButton(onClick = onToggleFullscreen) {
            Icon(
                painterResource(if (isFullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen),
                stringResource(if (isFullscreen) R.string.player_exit_fullscreen else R.string.player_fullscreen),
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun SpeedMenu(controller: PlayerController, onBusyChange: (Boolean) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    fun setOpen(open: Boolean) {
        isOpen = open
        onBusyChange(open)
    }
    Box {
        TextButton(onClick = { setOpen(true) }) {
            Text(SPEEDS.getValue(controller.rate), color = Color.White)
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { setOpen(false) }) {
            SPEEDS.forEach { (rate, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        controller.changeRate(rate)
                        setOpen(false)
                    },
                )
            }
        }
    }
}

/** Hides the system bars and turns the screen sideways for as long as this is shown. */
@Composable
fun FullscreenMode() {
    val activity = LocalActivity.current ?: return
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

@Composable
private fun Message(text: String, onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Button(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}

@Composable
private fun errorText(error: PlayerError) = stringResource(
    if (error == PlayerError.UNKNOWN) R.string.player_error_network else R.string.player_error,
)

/** Whether enough of the video has played for it to go full screen by itself. */
internal fun isUnderWay(position: Float, duration: Float) = duration > 0 && position >= duration * UNDER_WAY_FRACTION

internal fun formatTime(seconds: Float): String {
    val total = seconds.toInt()
    val hours = total / 3600
    val rest = "%02d:%02d".format(total % 3600 / 60, total % 60)
    return if (hours > 0) "$hours:$rest" else rest
}

private val SCRIM = Color.Black.copy(alpha = 0.55f)
private const val CONTROLS_VISIBLE_MS = 3_500L
private const val SLOW_START_MS = 6_000L
private const val NEXT_VIDEO_DELAY_S = 5
private const val UNDER_WAY_FRACTION = 0.05f

private val SPEEDS = mapOf(
    PlaybackRate.RATE_0_5 to "0.5×",
    PlaybackRate.RATE_0_75 to "0.75×",
    PlaybackRate.RATE_1 to "1×",
    PlaybackRate.RATE_1_25 to "1.25×",
    PlaybackRate.RATE_1_5 to "1.5×",
    PlaybackRate.RATE_2 to "2×",
)
