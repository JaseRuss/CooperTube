package com.jaseruss.coopertube.ui.kid

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jaseruss.coopertube.R

/** Every theme is shown as a small picture of itself, so that it can be picked without reading. */
@Composable
fun ThemePicker(current: KidTheme, onPick: (KidTheme) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(16.dp).widthIn(max = 820.dp),
        ) { ThemeChoices(current, onPick, onDismiss) }
    }
}

@Composable
internal fun ThemeChoices(current: KidTheme, onPick: (KidTheme) -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.theme_pick), Modifier.weight(1f).padding(start = 8.dp),
                style = MaterialTheme.typography.headlineMedium,
            )
            RoundButton(onDismiss) { Icon(Icons.Default.Close, stringResource(R.string.theme_close)) }
        }
        BoxWithConstraints {
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (maxWidth >= 480.dp) 3 else 2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(KidTheme.entries) { theme -> ThemeTile(theme, isPicked = theme == current) { onPick(theme) } }
            }
        }
    }
}

@Composable
private fun ThemeTile(theme: KidTheme, isPicked: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(5.dp, if (isPicked) MaterialTheme.colorScheme.primary else Color.Transparent),
        color = theme.colors.surfaceContainer,
        contentColor = theme.colors.onSurface,
        interactionSource = interaction,
        modifier = Modifier
            .springy(interaction)
            .fillMaxWidth()
            .aspectRatio(1.2f)
            .semantics { selected = isPicked; role = Role.RadioButton },
    ) {
        Box {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val density = LocalDensity.current
                // Everything in a scene is measured in dp, so smaller dp make a smaller picture
                CompositionLocalProvider(LocalDensity provides Density(density.density * 0.55f)) {
                    Scene(theme, Modifier.fillMaxWidth().weight(1f), isMoving = false)
                }
                Text(
                    stringResource(theme.title), Modifier.padding(top = 6.dp, bottom = 9.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (isPicked) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(32.dp),
                ) { Icon(Icons.Default.Check, contentDescription = null, Modifier.padding(5.dp)) }
            }
        }
    }
}
