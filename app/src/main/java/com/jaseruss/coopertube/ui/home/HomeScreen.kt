package com.jaseruss.coopertube.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.repository.SyncStatus
import com.jaseruss.coopertube.ui.components.VideoCard
import com.jaseruss.coopertube.ui.kid.Confetti
import com.jaseruss.coopertube.ui.kid.KidTheme
import com.jaseruss.coopertube.ui.kid.LocalKidTheme
import com.jaseruss.coopertube.ui.kid.RoundButton
import com.jaseruss.coopertube.ui.kid.Scene
import com.jaseruss.coopertube.ui.kid.ThemePicker
import com.jaseruss.coopertube.ui.kid.springy

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    isUpdateWaiting: Boolean,
    onPlay: (videoId: String, fromFavourites: Boolean) -> Unit,
    onPickTheme: (KidTheme) -> Unit,
    onManage: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sync by viewModel.syncStatus.collectAsStateWithLifecycle()
    HomePage(
        state, sync, isUpdateWaiting,
        HomeActions(
            select = viewModel::select,
            loadMore = viewModel::loadMore,
            setFavourite = viewModel::setFavourite,
            setShownInLatest = viewModel::setShownInLatest,
            play = { onPlay(it, state?.section == HomeSection.Favourites) },
            refresh = viewModel::refresh,
            pickTheme = onPickTheme,
            manage = onManage,
        ),
    )
}

internal class HomeActions(
    val select: (HomeSection) -> Unit = {},
    val loadMore: (shown: Int) -> Unit = {},
    val setFavourite: (videoId: String, isFavourite: Boolean) -> Unit = { _, _ -> },
    val setShownInLatest: (channelId: String, isShown: Boolean) -> Unit = { _, _ -> },
    val play: (videoId: String) -> Unit = {},
    val refresh: () -> Unit = {},
    val pickTheme: (KidTheme) -> Unit = {},
    val manage: () -> Unit = {},
)

@Composable
internal fun HomePage(state: HomeState?, sync: SyncStatus, isUpdateWaiting: Boolean, actions: HomeActions) {
    val theme = LocalKidTheme.current
    var isPickingTheme by rememberSaveable { mutableStateOf(false) }
    var themesPicked by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        val statusBar = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        Scene(theme, Modifier.fillMaxSize(), flightTop = statusBar + 4.dp)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            HomeHeader(sync, actions, onChangeTheme = { isPickingTheme = true })
            SyncBanner(sync)
            if (isUpdateWaiting) Banner(stringResource(R.string.home_update_waiting))
            if (state != null) HomeContent(state, sync, actions)
        }
        Confetti(themesPicked, theme, Modifier.fillMaxSize())
    }
    if (isPickingTheme) {
        ThemePicker(
            current = theme,
            onPick = {
                actions.pickTheme(it)
                themesPicked++
                isPickingTheme = false
            },
            onDismiss = { isPickingTheme = false },
        )
    }
}

@Composable
private fun HomeHeader(sync: SyncStatus, actions: HomeActions, onChangeTheme: () -> Unit) = BoxWithConstraints {
    val colors = MaterialTheme.colorScheme
    val isNarrow = maxWidth < 440.dp
    Row(
        Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 6.dp else 10.dp),
    ) {
        Surface(shape = MaterialTheme.shapes.large, color = colors.primary, shadowElevation = 3.dp) {
            Row(
                Modifier.padding(start = if (isNarrow) 14.dp else 8.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isNarrow) PlayBadge()
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.run { if (isNarrow) titleLarge else headlineSmall },
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        RoundButton(onChangeTheme, size = if (isNarrow) 48.dp else 56.dp, color = colors.primary) {
            Icon(painterResource(R.drawable.ic_palette), stringResource(R.string.theme_button), Modifier.size(32.dp))
        }
        RoundButton(actions.refresh, enabled = sync.activity == null) {
            Icon(Icons.Default.Refresh, stringResource(R.string.home_refresh))
        }
        RoundButton(actions.manage) {
            Icon(Icons.Default.Settings, stringResource(R.string.home_manage))
        }
    }
}

@Composable
private fun PlayBadge() {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(36.dp).background(colors.onPrimary, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.PlayArrow, contentDescription = null, Modifier.size(28.dp), tint = colors.primary)
    }
}

@Composable
private fun SyncBanner(sync: SyncStatus) {
    val hasProblem = sync.gitHubError != null || sync.channelErrors.isNotEmpty()
    val text = sync.activity ?: if (hasProblem) stringResource(R.string.home_sync_problem) else return
    Banner(text, isBusy = sync.activity != null)
}

@Composable
private fun Banner(text: String, isBusy: Boolean = false) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 3.dp)
            Text(text, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun HomeContent(state: HomeState, sync: SyncStatus, actions: HomeActions) {
    if (state.section == HomeSection.Latest && state.channels.isEmpty() && state.videos.isEmpty()) {
        EmptyHome(isLoading = sync.activity != null)
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize()) {
                LazyColumn(
                    modifier = Modifier.width(260.dp),
                    contentPadding = PaddingValues(start = 12.dp, end = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sections(state)) { SectionButton(it, state.section, actions.select, Modifier.fillMaxWidth()) }
                }
                VideoGrid(state, sync, actions)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(sections(state)) { SectionButton(it, state.section, actions.select) }
                }
                VideoGrid(state, sync, actions)
            }
        }
    }
}

private fun sections(state: HomeState): List<HomeSection> =
    listOf(HomeSection.Latest, HomeSection.Recents, HomeSection.Favourites) + state.channels.map(HomeSection::Channel)

@Composable
private fun sectionTitle(section: HomeSection) = when (section) {
    HomeSection.Latest -> stringResource(R.string.home_latest)
    HomeSection.Recents -> stringResource(R.string.home_recents)
    HomeSection.Favourites -> stringResource(R.string.home_favourites)
    is HomeSection.Channel -> section.channel.title
}

@Composable
private fun SectionButton(
    section: HomeSection,
    selected: HomeSection,
    onSelect: (HomeSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSelected = section == selected
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    Surface(
        selected = isSelected,
        onClick = { onSelect(section) },
        shape = MaterialTheme.shapes.large,
        color = if (isSelected) colors.primary else colors.surfaceContainer,
        contentColor = if (isSelected) colors.onPrimary else colors.onSurface,
        interactionSource = interaction,
        modifier = modifier.springy(interaction).semantics { role = Role.Tab },
    ) {
        Row(
            Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionBadge(section)
            Text(
                sectionTitle(section),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A channel's picture, with its first letter underneath for while there isn't one. */
@Composable
private fun SectionBadge(section: HomeSection) {
    val accents = LocalKidTheme.current.accents
    val accent = when (section) {
        HomeSection.Latest -> accents[0]
        HomeSection.Recents -> accents[1]
        HomeSection.Favourites -> accents[2]
        is HomeSection.Channel -> accents[section.channel.channelId.hashCode().mod(accents.size)]
    }
    Box(
        // The ring keeps the badge apart from a selected button of the same colour
        Modifier.size(42.dp).background(Color.White, CircleShape).padding(3.dp).clip(CircleShape).background(accent),
        contentAlignment = Alignment.Center,
    ) {
        val iconSize = Modifier.size(24.dp)
        when (section) {
            HomeSection.Latest -> Icon(Icons.Default.Home, null, iconSize, KidTheme.INK)
            HomeSection.Recents -> Icon(painterResource(R.drawable.ic_history), null, iconSize, KidTheme.INK)
            HomeSection.Favourites -> Icon(Icons.Default.Favorite, null, iconSize, KidTheme.INK)
            is HomeSection.Channel -> {
                Text(
                    section.channel.title.take(1).uppercase(),
                    color = KidTheme.INK,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.clearAndSetSemantics {},
                )
                AsyncImage(section.channel.thumbnailUrl, contentDescription = null, Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun VideoGrid(
    state: HomeState,
    sync: SyncStatus,
    actions: HomeActions,
) = key((state.section as? HomeSection.Channel)?.channel?.channelId ?: state.section) { // Each list starts from the top
    val gridState = rememberLazyGridState()
    val isNearEnd by remember {
        derivedStateOf {
            val layout = gridState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - LOAD_MORE_AHEAD
        }
    }
    LaunchedEffect(isNearEnd, state.videos.size) {
        if (isNearEnd) actions.loadMore(state.videos.size)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 220.dp),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            PageCard {
                Text(sectionTitle(state.section), style = MaterialTheme.typography.headlineSmall)
                state.videoCount?.let {
                    Text(
                        stringResource(R.string.home_video_count, it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                (state.section as? HomeSection.Channel)?.channel?.channelId?.let { channelId ->
                    ShowInLatestSwitch(channelId !in state.idsHiddenFromLatest) { actions.setShownInLatest(channelId, it) }
                }
            }
        }
        val emptyText = when (state.section) {
            // Without this the page would be blank, with no hint why
            HomeSection.Latest -> R.string.home_all_hidden.takeIf {
                state.channels.isNotEmpty() && state.channels.all { it.channelId in state.idsHiddenFromLatest }
            }
            HomeSection.Recents -> R.string.home_no_recents
            HomeSection.Favourites -> R.string.home_no_favourites
            else -> null
        }
        if (state.videos.isEmpty() && emptyText != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                PageCard { Text(stringResource(emptyText), style = MaterialTheme.typography.bodyLarge) }
            }
        } else if (state.videos.isEmpty() && sync.activity != null) {
            item(span = { GridItemSpan(maxLineSpan) }) { PageCard { Loading() } }
        }
        items(state.videos, key = { it.videoId }) { video ->
            VideoCard(
                video = video,
                isFavourite = video.videoId in state.favouriteIds,
                onSetFavourite = { actions.setFavourite(video.videoId, it) },
                onClick = { actions.play(video.videoId) },
            )
        }
    }
}

/** Keeps text readable on top of the scene. */
@Composable
private fun PageCard(content: @Composable ColumnScope.() -> Unit) {
    // The box lets the card be only as wide as what is in it
    Box(Modifier.padding(8.dp)) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), content = content)
        }
    }
}

@Composable
private fun ShowInLatestSwitch(isShown: Boolean, onSetShown: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.toggleable(value = isShown, role = Role.Switch, onValueChange = onSetShown),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.home_show_in_latest), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = isShown, onCheckedChange = null, modifier = Modifier.padding(vertical = 8.dp))
    }
}

@Composable
private fun EmptyHome(isLoading: Boolean) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PageCard {
            if (isLoading) {
                Loading()
            } else {
                Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.headlineMedium)
                Text(stringResource(R.string.home_empty_body), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun Loading() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.home_loading), textAlign = TextAlign.Center)
    }
}

private const val LOAD_MORE_AHEAD = 12
