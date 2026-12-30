package com.jaseruss.coopertube.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.local.PlayableVideo

/** Worked out from the ID, so nothing has to be stored. It loads only once the image is on screen. */
fun thumbnailUrl(videoId: String) = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

@Composable
fun VideoCard(
    video: PlayableVideo,
    isFavourite: Boolean,
    onSetFavourite: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box {
            Thumbnail(video.videoId, Modifier.fillMaxWidth())
            FavouriteButton(isFavourite, onSetFavourite, Modifier.align(Alignment.TopEnd))
        }
        VideoText(video)
    }
}

@Composable
fun FavouriteButton(isFavourite: Boolean, onSetFavourite: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconToggleButton(checked = isFavourite, onCheckedChange = onSetFavourite, modifier = modifier) {
        Icon(
            if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            stringResource(if (isFavourite) R.string.favourite_remove else R.string.favourite_add),
        )
    }
}

@Composable
fun VideoRow(video: PlayableVideo, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumbnail(video.videoId, Modifier.width(140.dp))
        VideoText(video)
    }
}

@Composable
private fun Thumbnail(videoId: String, modifier: Modifier) {
    AsyncImage(
        model = thumbnailUrl(videoId),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    )
}

@Composable
private fun VideoText(video: PlayableVideo) {
    Column {
        Text(
            video.title ?: stringResource(R.string.video_untitled),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        video.channelTitle?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
