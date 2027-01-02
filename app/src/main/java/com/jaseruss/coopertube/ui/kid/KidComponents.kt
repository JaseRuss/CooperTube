package com.jaseruss.coopertube.ui.kid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Shrinks a little while it is pressed and springs back, so every tap feels like a real button. */
fun Modifier.springy(interaction: MutableInteractionSource): Modifier = composed {
    val isPressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (isPressed) 0.93f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun RoundButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    enabled: Boolean = true,
    icon: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = color,
        shadowElevation = 3.dp,
        interactionSource = interaction,
        modifier = modifier.springy(interaction).size(size),
    ) { Box(contentAlignment = Alignment.Center) { icon() } }
}

private class Piece(val angle: Double, val speed: Float, val size: Float, val turn: Float, val color: Color, val isStar: Boolean)

/** Throws confetti from the middle of the page once for every new [burst] above zero. It takes no touches. */
@Composable
fun Confetti(burst: Int, theme: KidTheme, modifier: Modifier = Modifier) {
    val time = remember { Animatable(1f) }
    LaunchedEffect(burst) {
        if (burst > 0) {
            time.snapTo(0f)
            time.animateTo(1f, tween(1_400))
        }
    }
    if (time.value >= 1f) return
    val pieces = remember(burst, theme) {
        val random = Random(burst)
        List(60) {
            Piece(
                angle = random.nextDouble() * 2 * PI, speed = 0.25f + random.nextFloat() * 0.75f,
                size = 7f + random.nextFloat() * 9f, turn = random.nextFloat() * 720f - 360f,
                color = theme.accents.random(random), isStar = random.nextBoolean(),
            )
        }
    }
    Canvas(modifier) {
        val t = time.value
        val spread = 1 - (1 - t) * (1 - t) * (1 - t)
        pieces.forEach { piece ->
            val reach = size.minDimension * 0.75f * piece.speed * spread
            val at = Offset(
                center.x + (reach * cos(piece.angle)).toFloat(),
                center.y + (reach * sin(piece.angle)).toFloat() + size.height * 0.35f * t * t,
            )
            val color = piece.color.copy(alpha = (3 * (1 - t)).coerceAtMost(1f))
            val r = piece.size.dp.toPx()
            rotate(piece.turn * t, at) {
                if (piece.isStar) star(at.x, at.y, r, color) else box(at.x - r / 2, at.y - r, r, r * 1.6f, r / 4, color)
            }
        }
    }
}
