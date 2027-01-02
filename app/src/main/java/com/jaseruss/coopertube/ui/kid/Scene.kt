package com.jaseruss.coopertube.ui.kid

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * The picture behind a page. The still part is drawn once and kept as an image. What moves is drawn once as
 * well and then only shifted about, which is light enough for a cheap tablet.
 *
 * [flightTop] is how far from the top the things that fly or swim past should be.
 */
@Composable
fun Scene(theme: KidTheme, modifier: Modifier = Modifier, isMoving: Boolean = true, flightTop: Dp = 8.dp) {
    BoxWithConstraints(modifier.clipToBounds()) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            when (theme) {
                KidTheme.SPACE -> space()
                KidTheme.OCEAN -> ocean()
                KidTheme.DINOSAURS -> dinosaurs()
                KidTheme.BRICKS -> bricks()
                KidTheme.CAMPING -> camping()
                KidTheme.RAINBOW -> rainbowLand()
            }
        }
        if (isMoving) MovingParts(theme, flightTop) else StillParts(theme)
    }
}

/** What would otherwise be missing from a picture without movement. */
@Composable
private fun StillParts(theme: KidTheme) {
    if (theme == KidTheme.CAMPING) Canvas(Modifier.fillMaxSize()) { sprite(146.dp.toPx(), size.height - 96.dp.toPx(), 52.dp.toPx()) { flame() } }
}

@Composable
private fun BoxWithConstraintsScope.MovingParts(theme: KidTheme, top: Dp) {
    when (theme) {
        KidTheme.SPACE -> {
            Glow(0.32f, top + 14.dp, 1_900) { star(50f, 50f, 48f, Color(0xFFFFF3C4), points = 4, inner = 0.25f) }
            Glow(0.56f, top + 52.dp, 2_600) { star(50f, 50f, 48f, Color(0xFFBDEBFF), points = 4, inner = 0.25f) }
            Glow(0.08f, maxHeight * 0.62f, 2_200) { star(50f, 50f, 48f, Color(0xFFFFD0E6), points = 4, inner = 0.25f) }
            FlyBy(top, 76.dp, 15_000) { rocket() }
        }
        KidTheme.OCEAN -> {
            FlyBy(top, 62.dp, 17_000) { fish(Color(0xFFFF9F43), Color(0xFFE8590C)) }
            FlyBy(top + 34.dp, 46.dp, 23_000, toRight = false, delayMs = 6_000) { fish(Color(0xFFFFD84D), Color(0xFF7048E8)) }
            listOf(0.05f to 9_000, 0.14f to 12_000, 0.5f to 10_500, 0.93f to 13_000).forEach { (x, ms) -> Bubble(x, ms) }
        }
        KidTheme.DINOSAURS -> FlyBy(top, 78.dp, 16_000) { pterodactyl() }
        KidTheme.BRICKS -> FlyBy(top, 78.dp, 14_000) { brickHelicopter() }
        KidTheme.CAMPING -> {
            FlyBy(top, 70.dp, 9_000, travelPart = 0.25f) { shootingStar() }
            Flame()
            listOf(0.03f to 0.7f, 0.12f to 0.6f, 0.17f to 0.78f).forEachIndexed { i, (x, y) ->
                Glow(x, maxHeight * y, 1_500 + i * 500, 12.dp) { dot(50f, 50f, 48f, Color(0x55F6F48C)); dot(50f, 50f, 20f, Color(0xFFF9F7A8)) }
            }
        }
        KidTheme.RAINBOW -> FlyBy(top, 84.dp, 26_000) { balloon() }
    }
}

/** Crosses the page over and over, bobbing a little. It spends [travelPart] of the time on the way. */
@Composable
private fun BoxWithConstraintsScope.FlyBy(
    top: Dp,
    size: Dp,
    durationMs: Int,
    toRight: Boolean = true,
    delayMs: Int = 0,
    travelPart: Float = 0.85f,
    draw: DrawScope.() -> Unit,
) {
    val time by rememberInfiniteTransition("fly by").animateFloat(
        0f, 1f, infiniteRepeatable(tween(durationMs, easing = LinearEasing), initialStartOffset = StartOffset(delayMs)), "time",
    )
    val width = maxWidth
    Canvas(
        Modifier.size(size).graphicsLayer {
            val done = (time / travelPart).coerceAtMost(1f)
            val x = -size.toPx() + (width + size).toPx() * done
            translationX = if (toRight) x else width.toPx() - size.toPx() - x
            translationY = top.toPx() + 6.dp.toPx() * sin(done * 8 * PI).toFloat()
            scaleX = if (toRight) 1f else -1f
        },
    ) { sprite(0f, 0f, this.size.width, draw) }
}

/** Fades in and out in one place. */
@Composable
private fun BoxWithConstraintsScope.Glow(x: Float, y: Dp, durationMs: Int, size: Dp = 20.dp, draw: DrawScope.() -> Unit) {
    val glow by rememberInfiniteTransition("glow").animateFloat(
        0.15f, 1f, infiniteRepeatable(tween(durationMs), RepeatMode.Reverse), "alpha",
    )
    val left = maxWidth * x
    Canvas(
        Modifier.size(size).graphicsLayer {
            translationX = left.toPx()
            translationY = y.toPx()
            alpha = glow
            scaleX = 0.6f + 0.4f * glow
            scaleY = scaleX
        },
    ) { sprite(0f, 0f, this.size.width, draw) }
}

@Composable
private fun BoxWithConstraintsScope.Bubble(x: Float, durationMs: Int) {
    val time by rememberInfiniteTransition("bubble").animateFloat(
        0f, 1f, infiniteRepeatable(tween(durationMs, easing = LinearEasing)), "time",
    )
    val left = maxWidth * x
    val height = maxHeight
    Canvas(
        Modifier.size(18.dp).graphicsLayer {
            translationX = left.toPx() + 8.dp.toPx() * sin(time * 6 * PI).toFloat()
            translationY = height.toPx() * (1 - time)
            alpha = (4 * (1 - time)).coerceAtMost(0.9f)
        },
    ) {
        dot(center.x, center.y, size.width / 2, Color(0x66FFFFFF))
        dot(center.x - size.width * 0.15f, center.y - size.width * 0.15f, size.width * 0.13f, Color.White)
    }
}

@Composable
private fun BoxWithConstraintsScope.Flame() {
    val flicker by rememberInfiniteTransition("flame").animateFloat(
        0.86f, 1.08f, infiniteRepeatable(tween(420), RepeatMode.Reverse), "height",
    )
    val bottom = maxHeight
    Canvas(
        Modifier.align(Alignment.TopStart).size(52.dp).graphicsLayer {
            translationX = 146.dp.toPx()
            translationY = (bottom - 96.dp).toPx()
            transformOrigin = TransformOrigin(0.5f, 1f)
            scaleY = flicker
            scaleX = 2f - flicker
        },
    ) { sprite(0f, 0f, size.width) { flame() } }
}

// The still pictures. Most of what matters is along the top and in the bottom left corner, because the videos
// cover the rest.

/** Whether there is space for more than what stands in the left corner. */
private val DrawScope.isRoomy get() = size.width > 600.dp.toPx()

private fun DrawScope.sky(top: Color, middle: Color, bottom: Color) =
    drawRect(Brush.verticalGradient(listOf(top, middle, bottom)))

private fun DrawScope.stars(count: Int, below: Float = 1f) {
    val random = Random(7)
    repeat(count) {
        val at = Offset(random.nextFloat() * size.width, random.nextFloat() * size.height * below)
        drawCircle(Color.White, (0.7f + random.nextFloat() * 1.5f).dp.toPx(), at, alpha = 0.35f + random.nextFloat() * 0.6f)
    }
}

/** A hill as wide as the page. [height] is at its edges and [rise] is how much higher its middle is. */
private fun DrawScope.hill(height: Dp, rise: Dp, color: Color, from: Float = 0f, to: Float = 1f) = shape(color) {
    val left = size.width * from
    val right = size.width * to
    val edge = size.height - height.toPx()
    moveTo(left, size.height)
    lineTo(left, edge)
    quadraticTo((left + right) / 2, edge - 2 * rise.toPx(), right, edge)
    lineTo(right, size.height)
    close()
}

/** A drawing that stands on the bottom of the page. [lift] raises it. */
private fun DrawScope.standing(x: Dp, size: Dp, lift: Dp = 0.dp, draw: DrawScope.() -> Unit) =
    sprite(x.toPx(), this.size.height - (size + lift).toPx(), size.toPx(), draw)

private fun DrawScope.standing(x: Float, size: Dp, lift: Dp = 0.dp, draw: DrawScope.() -> Unit) =
    sprite(this.size.width * x, this.size.height - (size + lift).toPx(), size.toPx(), draw)

private fun DrawScope.hanging(x: Float, top: Dp, size: Dp, draw: DrawScope.() -> Unit) =
    sprite(this.size.width * x, top.toPx(), size.toPx(), draw)

private fun DrawScope.space() {
    sky(Color(0xFF0B0F33), Color(0xFF241A5E), Color(0xFF4A2A86))
    drawCircle(
        Brush.radialGradient(listOf(Color(0x559B5DE5), Color.Transparent), Offset(size.width * 0.8f, size.height * 0.3f), size.minDimension * 0.7f),
        size.minDimension * 0.7f, Offset(size.width * 0.8f, size.height * 0.3f),
    )
    stars(110)
    hanging(0.6f, 6.dp, 104.dp) { ringedPlanet() }
    hanging(0.4f, 20.dp, 30.dp) { dot(50f, 50f, 48f, Color(0xFF7BE0FF)); oval(18f, 30f, 50f, 14f, Color(0x55FFFFFF)) }
    hill(34.dp, 30.dp, Color(0xFF8E86C9), from = -0.15f, to = 1.1f)
    hill(16.dp, 30.dp, Color(0xFFABA4DF), from = -0.15f, to = 1.1f)
    listOf(Triple(0.03f, 22.dp, 30.dp), Triple(0.3f, 34.dp, 44.dp), Triple(0.55f, 30.dp, 26.dp), Triple(0.85f, 20.dp, 40.dp))
        .forEach { (x, lift, w) ->
            val at = Offset(size.width * x, size.height - lift.toPx())
            drawOval(Color(0x553B3478), at, Size(w.toPx(), w.toPx() * 0.36f))
        }
    standing(96.dp, 96.dp, 34.dp) { alien() }
}

private fun DrawScope.ocean() {
    sky(Color(0xFF7BE3F2), Color(0xFF2FA9D6), Color(0xFF1466A8))
    // Light falling through the water
    listOf(0.1f, 0.34f, 0.58f, 0.82f).forEach { x ->
        val left = size.width * x
        val beam = size.width * 0.07f
        drawPath(
            Path().apply {
                moveTo(left, 0f); lineTo(left + beam, 0f)
                lineTo(left - beam, size.height); lineTo(left - beam * 4, size.height); close()
            },
            Brush.verticalGradient(listOf(Color(0x4DFFFFFF), Color.Transparent)),
        )
    }
    hill(30.dp, 26.dp, Color(0xFFE9C98B), from = -0.1f, to = 1.2f)
    standing(8.dp, 104.dp, 12.dp) { seaweed(Color(0xFF1FA67A)) }
    standing(196.dp, 78.dp, 20.dp) { seaweed(Color(0xFF58C96B)) }
    standing(0.5f, 110.dp, 20.dp) { seaweed(Color(0xFF1FA67A)) }
    standing(0.9f, 120.dp, 10.dp) { seaweed(Color(0xFF58C96B)) }
    hill(12.dp, 22.dp, Color(0xFFF7DFA5), from = -0.1f, to = 1.2f)
    standing(98.dp, 92.dp, 18.dp) { crab() }
    standing(66.dp, 26.dp, 14.dp) { star(50f, 50f, 48f, Color(0xFFFF8787), inner = 0.55f) }
}

private fun DrawScope.dinosaurs() {
    sky(Color(0xFF8FDDF0), Color(0xFFD3F2D0), Color(0xFFFDF2B5))
    hanging(0.9f, 12.dp, 64.dp) { dot(50f, 50f, 50f, Color(0x55FFD166)); dot(50f, 50f, 36f, Color(0xFFFFD166)) }
    hanging(0.36f, 16.dp, 60.dp) { cloud(Color(0xCCFFFFFF)) }
    hanging(0.66f, 4.dp, 76.dp) { cloud(Color(0xCCFFFFFF)) }
    standing(0.62f, 190.dp, 40.dp) { volcano() }
    hill(70.dp, 40.dp, Color(0xFFA9D977), from = -0.2f, to = 0.8f)
    hill(54.dp, 46.dp, Color(0xFF8CCB63), from = 0.35f, to = 1.3f)
    standing(0.dp, 92.dp, 26.dp) { fern(Color(0xFF3E9B4F)) }
    standing(56.dp, 156.dp, 26.dp) { longNeck() }
    hill(24.dp, 12.dp, Color(0xFF6DB44E), from = -0.1f, to = 1.1f)
    standing(196.dp, 66.dp, 4.dp) { fern(Color(0xFF2F7D46)) }
    standing(0.55f, 80.dp) { fern(Color(0xFF3E9B4F)) }
    standing(0.9f, 110.dp) { fern(Color(0xFF2F7D46)) }
}

private fun DrawScope.bricks() {
    sky(Color(0xFF58B7FF), Color(0xFF8ACDFF), Color(0xFFBDE4FF))
    fun DrawScope.brickCloud() {
        brick(20f, 30f, 3, Color.White, 20f)
        brick(0f, 50f, 5, Color.White, 20f)
    }
    hanging(0.36f, 10.dp, 66.dp) { brickCloud() }
    hanging(0.62f, 22.dp, 52.dp) { brickCloud() }
    hanging(0.03f, 130.dp, 60.dp) { brickCloud() }
    hanging(0.92f, 180.dp, 70.dp) { brickCloud() }
    standing(20.dp, 176.dp, 34.dp) { brickCastle() }
    if (isRoomy) {
        standing(0.5f, 130.dp, 34.dp) { brickCastle() }
        standing(0.86f, 160.dp, 34.dp) { brickCastle() }
    }
    // The baseplate everything stands on
    val unit = 22.dp.toPx()
    val top = size.height - 36.dp.toPx()
    var x = 0f
    while (x < size.width) {
        drawRoundRect(
            Color(0xFF46B955), Offset(x + unit * 0.2f, top - unit * 0.28f), Size(unit * 0.6f, unit * 0.5f),
            CornerRadius(3.dp.toPx()),
        )
        x += unit
    }
    drawRect(Color(0xFF3BA64A), Offset(0f, top))
    drawRect(Color(0xFF2F8C3D), Offset(0f, size.height - 10.dp.toPx()))
}

private fun DrawScope.camping() {
    sky(Color(0xFF0C1233), Color(0xFF3B3A72), Color(0xFFF0A063))
    stars(80, below = 0.5f)
    hanging(0.68f, 14.dp, 66.dp) { dot(50f, 50f, 50f, Color(0x33FFF3C4)); dot(50f, 50f, 38f, Color(0xFFFFF3C4)); dot(40f, 42f, 7f, Color(0x33C9A86A)); dot(60f, 58f, 9f, Color(0x33C9A86A)) }
    val w = size.width
    val h = size.height
    val u = 1.dp.toPx()
    // On a small picture the mountains shrink, so that some sky is left
    val m = minOf(u, h * 0.5f / 320)
    polygon(
        Color(0xFF4C5A86), 0f, h, 0f, h - 190 * m, w * 0.14f, h - 290 * m, w * 0.3f, h - 170 * m, w * 0.48f, h - 320 * m,
        w * 0.7f, h - 180 * m, w * 0.86f, h - 280 * m, w, h - 190 * m, w, h,
    )
    hill(70.dp, 30.dp, Color(0xFF24505A), from = -0.1f, to = 1.1f)
    val random = Random(3)
    var x = -20f
    while (x * u < w) {
        standing(x.dp, (64 + random.nextInt(40)).dp, 56.dp) { pine(Color(0xFF1B4248)) }
        x += 52 + random.nextInt(30)
    }
    hill(40.dp, 14.dp, Color(0xFF17343A), from = -0.1f, to = 1.1f)
    standing(20.dp, 112.dp, 30.dp) { tent() }
    standing(138.dp, 68.dp, 30.dp) { campfireLogs() }
    standing(206.dp, 130.dp, 28.dp) { pine(Color(0xFF12313A)) }
    standing(0.93f, 170.dp, 24.dp) { pine(Color(0xFF12313A)) }
}

private fun DrawScope.rainbowLand() {
    sky(Color(0xFFA8DCFF), Color(0xFFE3D6FF), Color(0xFFFFD6EA))
    hanging(0.5f, 8.dp, 190.dp) { rainbow() }
    hanging(0.46f, 58.dp, 90.dp) { cloud(Color.White) }
    hanging(0.62f, 62.dp, 80.dp) { cloud(Color.White) }
    hanging(0.9f, 12.dp, 70.dp) { cloud(Color(0xE6FFFFFF)) }
    hill(60.dp, 30.dp, Color(0xFFB9EBC0), from = -0.1f, to = 0.9f)
    hill(46.dp, 30.dp, Color(0xFF9FE0B0), from = 0.3f, to = 1.2f)
    standing(20.dp, 150.dp, 30.dp) { lollipop(Color(0xFFFF8CC3), Color(0xFFFFFFFF)) }
    standing(112.dp, 110.dp, 30.dp) { lollipop(Color(0xFF86CBFF), Color(0xFFFFF0A8)) }
    standing(176.dp, 82.dp, 30.dp) { lollipop(Color(0xFFFFD45C), Color(0xFFFF8CC3)) }
    if (isRoomy) standing(0.52f, 130.dp, 24.dp) { lollipop(Color(0xFFCBA6FF), Color.White) }
    standing(0.9f, 150.dp, 24.dp) { lollipop(Color(0xFFFF8CC3), Color(0xFFFFF0A8)) }
    val step = 74.dp
    var x = (-24).dp
    while (x.toPx() < size.width) {
        standing(x, 110.dp, (-36).dp) { cloud(Color.White) }
        x += step
    }
}
