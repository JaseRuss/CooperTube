package com.jaseruss.coopertube.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.repository.SyncStatus
import com.jaseruss.coopertube.ui.components.VideoCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    isUpdateWaiting: Boolean,
    onPlay: (videoId: String, fromFavourites: Boolean) -> Unit,
    onManage: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sync by viewModel.syncStatus.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = viewModel::refresh, enabled = sync.activity == null) {
                        Icon(Icons.Default.Refresh, stringResource(R.string.home_refresh))
                    }
                    IconButton(onClick = onManage) {
                        Icon(Icons.Default.Settings, stringResource(R.string.home_manage))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            SyncBanner(sync)
            if (isUpdateWaiting) BannerText(stringResource(R.string.home_update_waiting))
            state?.let { current ->
                HomeContent(current, sync, viewModel) { onPlay(it, current.section == HomeSection.Favourites) }
            }
        }
    }
}

@Composable
private fun SyncBanner(sync: SyncStatus) {
    val hasProblem = sync.gitHubError != null || sync.channelErrors.isNotEmpty()
    val text = sync.activity ?: if (hasProblem) stringResource(R.string.home_sync_problem) else return
    if (sync.activity != null) LinearProgressIndicator(Modifier.fillMaxWidth())
    BannerText(text)
}

@Composable
private fun BannerText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun HomeContent(
    state: HomeState,
    sync: SyncStatus,
    viewModel: HomeViewModel,
    onPlay: (videoId: String) -> Unit,
) {
    if (state.section == HomeSection.Latest && state.channels.isEmpty() && state.videos.isEmpty()) {
        EmptyHome(isLoading = sync.activity != null)
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth >= 600.dp) {
            Row(Modifier.fillMaxSize()) {
                ChannelPane(state, viewModel::select)
                VideoGrid(state, sync, viewModel::loadMore, viewModel::setFavourite, viewModel::setShownInLatest, onPlay)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                ChannelChips(state, viewModel::select)
                VideoGrid(state, sync, viewModel::loadMore, viewModel::setFavourite, viewModel::setShownInLatest, onPlay)
            }
        }
    }
}

@Composable
private fun ChannelPane(state: HomeState, onSelect: (HomeSection) -> Unit) {
    LazyColumn(
        modifier = Modifier.width(260.dp),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item {
            NavigationDrawerItem(
                icon = { Icon(Icons.Default.Home, contentDescription = null, Modifier.size(32.dp)) },
                label = { Text(stringResource(R.string.home_latest)) },
                selected = state.section == HomeSection.Latest,
                onClick = { onSelect(HomeSection.Latest) },
            )
        }
        item {
            NavigationDrawerItem(
                icon = { Icon(painterResource(R.drawable.ic_history), contentDescription = null, Modifier.size(32.dp)) },
                label = { Text(stringResource(R.string.home_recents)) },
                selected = state.section == HomeSection.Recents,
                onClick = { onSelect(HomeSection.Recents) },
            )
        }
        item {
            NavigationDrawerItem(
                icon = { Icon(Icons.Default.Favorite, contentDescription = null, Modifier.size(32.dp)) },
                label = { Text(stringResource(R.string.home_favourites)) },
                selected = state.section == HomeSection.Favourites,
                onClick = { onSelect(HomeSection.Favourites) },
            )
        }
        items(state.channels, key = { it.channelId }) { channel ->
            NavigationDrawerItem(
                icon = { ChannelImage(channel.thumbnailUrl) },
                label = { Text(channel.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                selected = state.section == HomeSection.Channel(channel),
                onClick = { onSelect(HomeSection.Channel(channel)) },
            )
        }
    }
}

@Composable
private fun ChannelChips(state: HomeState, onSelect: (HomeSection) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = state.section == HomeSection.Latest,
                onClick = { onSelect(HomeSection.Latest) },
                label = { Text(stringResource(R.string.home_latest)) },
            )
        }
        item {
            FilterChip(
                selected = state.section == HomeSection.Recents,
                onClick = { onSelect(HomeSection.Recents) },
                label = { Text(stringResource(R.string.home_recents)) },
            )
        }
        item {
            FilterChip(
                selected = state.section == HomeSection.Favourites,
                onClick = { onSelect(HomeSection.Favourites) },
                label = { Text(stringResource(R.string.home_favourites)) },
            )
        }
        items(state.channels, key = { it.channelId }) { channel ->
            FilterChip(
                selected = state.section == HomeSection.Channel(channel),
                onClick = { onSelect(HomeSection.Channel(channel)) },
                label = { Text(channel.title) },
            )
        }
    }
}

@Composable
private fun ChannelImage(url: String?) {
    AsyncImage(
        model = url,
        contentDescription = null,
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun VideoGrid(
    state: HomeState,
    sync: SyncStatus,
    onLoadMore: (shown: Int) -> Unit,
    onSetFavourite: (videoId: String, isFavourite: Boolean) -> Unit,
    onSetShownInLatest: (channelId: String, isShown: Boolean) -> Unit,
    onPlay: (videoId: String) -> Unit,
) = key((state.section as? HomeSection.Channel)?.channel?.channelId ?: state.section) { // Each list starts from the top
    val gridState = rememberLazyGridState()
    val isNearEnd by remember {
        derivedStateOf {
            val layout = gridState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - LOAD_MORE_AHEAD
        }
    }
    LaunchedEffect(isNearEnd, state.videos.size) {
        if (isNearEnd) onLoadMore(state.videos.size)
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 220.dp),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(8.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(8.dp)) {
                Text(
                    when (val section = state.section) {
                        HomeSection.Latest -> stringResource(R.string.home_latest)
                        HomeSection.Recents -> stringResource(R.string.home_recents)
                        HomeSection.Favourites -> stringResource(R.string.home_favourites)
                        is HomeSection.Channel -> section.channel.title
                    },
                    style = MaterialTheme.typography.headlineSmall,
                )
                state.videoCount?.let {
                    Text(
                        stringResource(R.string.home_video_count, it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                (state.section as? HomeSection.Channel)?.channel?.channelId?.let { channelId ->
                    ShowInLatestSwitch(channelId !in state.idsHiddenFromLatest) { onSetShownInLatest(channelId, it) }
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
                Text(stringResource(emptyText), Modifier.padding(8.dp))
            }
        } else if (state.videos.isEmpty() && sync.activity != null) {
            item(span = { GridItemSpan(maxLineSpan) }) { Loading() }
        }
        items(state.videos, key = { it.videoId }) { video ->
            VideoCard(
                video = video,
                isFavourite = video.videoId in state.favouriteIds,
                onSetFavourite = { onSetFavourite(video.videoId, it) },
                onClick = { onPlay(video.videoId) },
            )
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
        if (isLoading) {
            Loading()
        } else {
            Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.headlineMedium)
            Text(
                stringResource(R.string.home_empty_body),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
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
