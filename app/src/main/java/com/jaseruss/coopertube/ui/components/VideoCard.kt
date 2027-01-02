package com.jaseruss.coopertube.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jaseruss.coopertube.R
import com.jaseruss.coopertube.data.local.PlayableVideo
import com.jaseruss.coopertube.ui.kid.springy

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
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 2.dp,
        interactionSource = interaction,
        modifier = modifier.padding(8.dp).springy(interaction),
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                Thumbnail(video.videoId, Modifier.fillMaxWidth())
                FavouriteButton(isFavourite, onSetFavourite, Modifier.align(Alignment.TopEnd).padding(4.dp))
            }
            VideoText(video, Modifier.padding(start = 6.dp, end = 6.dp, bottom = 4.dp))
        }
    }
}

@Composable
fun FavouriteButton(isFavourite: Boolean, onSetFavourite: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(
        if (isFavourite) 1.25f else 1f, spring(Spring.DampingRatioHighBouncy, Spring.StiffnessMediumLow), label = "heart",
    )
    // The same colours in every theme, so the heart always looks like the heart
    FilledIconToggleButton(
        checked = isFavourite,
        onCheckedChange = onSetFavourite,
        colors = IconButtonDefaults.filledIconToggleButtonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF5B5B6B),
            checkedContainerColor = Color.White,
            checkedContentColor = Color(0xFFE0245E),
        ),
        modifier = modifier,
    ) {
        Icon(
            if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            stringResource(if (isFavourite) R.string.favourite_remove else R.string.favourite_add),
            Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}

@Composable
fun VideoRow(video: PlayableVideo, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        interactionSource = interaction,
        modifier = modifier.fillMaxWidth().springy(interaction),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Thumbnail(video.videoId, Modifier.width(140.dp))
            VideoText(video)
        }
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
private fun VideoText(video: PlayableVideo, modifier: Modifier = Modifier) {
    Column(modifier) {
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
