package com.jaseruss.coopertube.ui.kid

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// The drawings in the scenes. Each one is drawn on its own grid of 100 by 100, whatever its real size is.

internal fun DrawScope.sprite(x: Float, y: Float, size: Float, draw: DrawScope.() -> Unit) =
    withTransform({
        translate(x, y)
        scale(size / 100f, size / 100f, Offset.Zero)
    }, draw)

internal fun DrawScope.dot(x: Float, y: Float, radius: Float, color: Color) = drawCircle(color, radius, Offset(x, y))

internal fun DrawScope.oval(x: Float, y: Float, width: Float, height: Float, color: Color) =
    drawOval(color, Offset(x, y), Size(width, height))

internal fun DrawScope.box(x: Float, y: Float, width: Float, height: Float, corner: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(corner))

internal fun DrawScope.shape(color: Color, outline: Path.() -> Unit) = drawPath(Path().apply(outline), color)

internal fun DrawScope.line(color: Color, width: Float, route: Path.() -> Unit) =
    drawPath(Path().apply(route), color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))

internal fun DrawScope.polygon(color: Color, vararg points: Float) = shape(color) {
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
    close()
}

internal fun DrawScope.star(x: Float, y: Float, radius: Float, color: Color, points: Int = 5, inner: Float = 0.5f) =
    shape(color) {
        repeat(points * 2) { i ->
            val angle = PI * i / points - PI / 2
            val r = if (i % 2 == 0) radius else radius * inner
            val px = x + (r * cos(angle)).toFloat()
            val py = y + (r * sin(angle)).toFloat()
            if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
    }

private val White = Color.White
private val Dark = Color(0xFF26263A)

private fun DrawScope.eye(x: Float, y: Float, radius: Float) {
    dot(x, y, radius, White)
    dot(x + radius * 0.2f, y, radius * 0.6f, Dark)
    dot(x + radius * 0.4f, y - radius * 0.25f, radius * 0.2f, White)
}

// Space

/** Flies to the right. */
internal fun DrawScope.rocket() = rotate(75f, Offset(50f, 50f)) {
    shape(Color(0xFFFF9F1C)) { moveTo(40f, 78f); quadraticTo(50f, 122f, 60f, 78f); close() }
    shape(Color(0xFFFFE066)) { moveTo(44f, 78f); quadraticTo(50f, 102f, 56f, 78f); close() }
    shape(Color(0xFFEF476F)) { moveTo(36f, 48f); quadraticTo(14f, 62f, 20f, 86f); lineTo(38f, 74f); close() }
    shape(Color(0xFFEF476F)) { moveTo(64f, 48f); quadraticTo(86f, 62f, 80f, 86f); lineTo(62f, 74f); close() }
    shape(Color(0xFFF4F6FF)) {
        moveTo(50f, 2f)
        cubicTo(74f, 22f, 72f, 58f, 64f, 80f)
        lineTo(36f, 80f)
        cubicTo(28f, 58f, 26f, 22f, 50f, 2f)
        close()
    }
    shape(Color(0xFFEF476F)) { moveTo(50f, 2f); quadraticTo(64f, 13f, 67f, 27f); lineTo(33f, 27f); quadraticTo(36f, 13f, 50f, 2f); close() }
    dot(50f, 44f, 11f, Color(0xFF3A4A9F))
    dot(50f, 44f, 8f, Color(0xFF7BE0FF))
    dot(47f, 41f, 2.5f, White)
}

internal fun DrawScope.ringedPlanet() {
    rotate(-18f, Offset(50f, 50f)) {
        drawOval(Color(0xFFFFE3A3), Offset(2f, 38f), Size(96f, 24f), style = Stroke(6f))
        dot(50f, 50f, 29f, Color(0xFFFF8FAB))
        oval(24f, 36f, 52f, 8f, Color(0x33FFFFFF))
        oval(24f, 54f, 50f, 9f, Color(0x40B5179E))
        // The front half of the ring goes over the planet
        drawArc(Color(0xFFFFE3A3), 0f, 180f, false, Offset(2f, 38f), Size(96f, 24f), style = Stroke(6f))
    }
}

internal fun DrawScope.alien() {
    line(Color(0xFF6BD66F), 4f) { moveTo(38f, 30f); lineTo(30f, 10f) }
    line(Color(0xFF6BD66F), 4f) { moveTo(62f, 30f); lineTo(70f, 10f) }
    dot(30f, 9f, 6f, Color(0xFFFFC93C))
    dot(70f, 9f, 6f, Color(0xFFFFC93C))
    box(28f, 58f, 44f, 44f, 20f, Color(0xFF59C15E))
    line(Color(0xFF59C15E), 9f) { moveTo(70f, 74f); quadraticTo(90f, 70f, 92f, 50f) }
    line(Color(0xFF59C15E), 9f) { moveTo(30f, 74f); quadraticTo(14f, 80f, 12f, 92f) }
    oval(16f, 20f, 68f, 54f, Color(0xFF8BE88E))
    eye(35f, 44f, 9f)
    eye(65f, 44f, 9f)
    eye(50f, 34f, 8f)
    line(Dark, 3f) { moveTo(38f, 59f); quadraticTo(50f, 69f, 62f, 59f) }
}

// Ocean

/** Swims to the right. */
internal fun DrawScope.fish(body: Color, stripe: Color) {
    shape(stripe) { moveTo(26f, 50f); lineTo(2f, 26f); quadraticTo(10f, 50f, 2f, 74f); close() }
    shape(stripe) { moveTo(40f, 28f); quadraticTo(56f, 6f, 72f, 30f); close() }
    oval(16f, 24f, 78f, 52f, body)
    shape(White) { moveTo(50f, 24.5f); quadraticTo(62f, 50f, 50f, 75.5f); lineTo(41f, 74f); quadraticTo(52f, 50f, 41f, 26f); close() }
    shape(stripe) { moveTo(44f, 54f); quadraticTo(34f, 74f, 52f, 66f); close() }
    eye(76f, 44f, 7f)
    line(Dark, 2.5f) { moveTo(82f, 57f); quadraticTo(86f, 60f, 90f, 56f) }
}

internal fun DrawScope.seaweed(color: Color) {
    line(color, 9f) { moveTo(30f, 104f); cubicTo(10f, 74f, 50f, 54f, 28f, 20f) }
    line(color, 9f) { moveTo(52f, 104f); cubicTo(74f, 70f, 34f, 46f, 58f, 4f) }
    line(color, 9f) { moveTo(74f, 104f); cubicTo(60f, 80f, 92f, 64f, 78f, 36f) }
}

internal fun DrawScope.crab() {
    val shell = Color(0xFFFF6B5E)
    val limb = Color(0xFFE24F43)
    for (side in listOf(-1f, 1f)) {
        repeat(3) { i ->
            line(limb, 4.5f) {
                moveTo(50f + side * 24f, 66f + i * 5f)
                quadraticTo(50f + side * (40f + i), 64f + i * 6f, 50f + side * (42f - i * 4f), 84f + i * 5f)
            }
        }
        line(limb, 6f) { moveTo(50f + side * 26f, 56f); quadraticTo(50f + side * 44f, 52f, 50f + side * 38f, 32f) }
        drawArc(
            shell, if (side > 0) -60f else -90f, 300f, true, Offset(50f + side * 37f - 12f, 14f), Size(24f, 24f),
        )
        line(limb, 4f) { moveTo(50f + side * 9f, 50f); lineTo(50f + side * 10f, 36f) }
    }
    oval(20f, 46f, 60f, 42f, shell)
    eye(40f, 34f, 7f)
    eye(60f, 34f, 7f)
    line(Dark, 3f) { moveTo(40f, 66f); quadraticTo(50f, 76f, 60f, 66f) }
}

// Dinosaurs

internal fun DrawScope.longNeck() {
    val skin = Color(0xFF58B368)
    val far = Color(0xFF43935A)
    box(33f, 66f, 11f, 32f, 5f, far)
    box(59f, 66f, 11f, 32f, 5f, far)
    line(skin, 9f) { moveTo(30f, 62f); quadraticTo(12f, 62f, 3f, 82f) }
    line(skin, 17f) { moveTo(64f, 58f); cubicTo(82f, 50f, 72f, 26f, 80f, 15f) }
    oval(20f, 42f, 56f, 36f, skin)
    oval(70f, 5f, 28f, 19f, skin)
    oval(32f, 60f, 32f, 16f, Color(0xFFBDE7A8))
    box(25f, 64f, 12f, 35f, 5f, skin)
    box(51f, 64f, 12f, 35f, 5f, skin)
    listOf(34f to 50f, 46f to 47f, 58f to 51f, 41f to 56f).forEach { (x, y) -> dot(x, y, 3.2f, far) }
    eye(84f, 12f, 4f)
    line(Dark, 1.8f) { moveTo(87f, 18f); quadraticTo(92f, 20f, 95f, 15f) }
}

/** Flies to the right. */
internal fun DrawScope.pterodactyl() {
    val skin = Color(0xFFFF9C5B)
    val wing = Color(0xFFE67A3C)
    shape(wing) { moveTo(56f, 52f); quadraticTo(44f, 8f, 8f, 8f); quadraticTo(22f, 24f, 20f, 34f); quadraticTo(32f, 34f, 34f, 52f); close() }
    oval(30f, 44f, 38f, 18f, skin)
    shape(skin) { moveTo(34f, 50f); lineTo(14f, 62f); lineTo(38f, 58f); close() }
    shape(wing) { moveTo(50f, 54f); quadraticTo(54f, 20f, 88f, 6f); quadraticTo(78f, 24f, 82f, 34f); quadraticTo(70f, 38f, 66f, 54f); close() }
    line(skin, 8f) { moveTo(62f, 52f); lineTo(74f, 48f) }
    shape(skin) { moveTo(70f, 40f); lineTo(52f, 36f); lineTo(70f, 52f); close() }
    oval(66f, 39f, 18f, 14f, skin)
    polygon(Color(0xFFFFD166), 80f, 41f, 99f, 50f, 79f, 52f)
    eye(76f, 44f, 3.5f)
}

internal fun DrawScope.volcano() {
    dot(40f, 10f, 9f, Color(0x99FFFFFF))
    dot(54f, 3f, 12f, Color(0x99FFFFFF))
    dot(66f, 11f, 8f, Color(0x99FFFFFF))
    shape(Color(0xFF9C6B4F)) { moveTo(36f, 24f); lineTo(64f, 24f); quadraticTo(74f, 70f, 104f, 100f); lineTo(-4f, 100f); quadraticTo(26f, 70f, 36f, 24f); close() }
    shape(Color(0xFFFF6B35)) {
        moveTo(36f, 24f); lineTo(64f, 24f); lineTo(67f, 40f)
        quadraticTo(62f, 56f, 58f, 40f); quadraticTo(53f, 76f, 47f, 44f); quadraticTo(40f, 58f, 33f, 38f)
        close()
    }
    oval(36f, 20f, 28f, 8f, Color(0xFFFFC93C))
}

internal fun DrawScope.fern(color: Color) {
    listOf(-62f, -34f, 0f, 34f, 62f).forEach { angle ->
        rotate(angle, Offset(50f, 100f)) {
            shape(color) { moveTo(50f, 102f); quadraticTo(34f, 60f, 50f, 22f); quadraticTo(66f, 60f, 50f, 102f); close() }
        }
    }
}

// Bricks

internal fun DrawScope.brick(x: Float, y: Float, studs: Int, color: Color, unit: Float = 12f) {
    repeat(studs) { box(x + unit * (it + 0.2f), y - unit * 0.28f, unit * 0.6f, unit * 0.5f, unit * 0.1f, color) }
    box(x, y, unit * studs, unit, unit * 0.1f, color)
    box(x, y + unit * 0.82f, unit * studs, unit * 0.18f, unit * 0.08f, Color(0x2E000000))
    box(x + unit * 0.1f, y + unit * 0.1f, unit * studs - unit * 0.2f, unit * 0.12f, unit * 0.06f, Color(0x40FFFFFF))
}

internal fun DrawScope.brickCastle() {
    val red = Color(0xFFE63946)
    val yellow = Color(0xFFFFD60A)
    val blue = Color(0xFF2F80ED)
    val green = Color(0xFF3BB54A)
    val rows = listOf(
        // From the ground up: each brick's left edge, its studs and its colour
        88f to listOf(Triple(2f, 3, red), Triple(62f, 3, blue)),
        76f to listOf(Triple(2f, 2, yellow), Triple(26f, 1, green), Triple(62f, 1, red), Triple(74f, 2, yellow)),
        64f to listOf(Triple(2f, 3, blue), Triple(38f, 2, red), Triple(62f, 3, green)),
        52f to listOf(Triple(2f, 1, green), Triple(14f, 4, yellow), Triple(62f, 3, red)),
        40f to listOf(Triple(2f, 2, red), Triple(74f, 2, blue)),
        28f to listOf(Triple(2f, 2, blue), Triple(74f, 2, yellow)),
    )
    rows.forEach { (y, bricks) -> bricks.forEach { (x, studs, color) -> brick(x, y, studs, color) } }
    for ((x, color) in listOf(14f to red, 86f to green)) {
        line(Color(0xFF5B6478), 2f) { moveTo(x, 24f); lineTo(x, 2f) }
        polygon(color, x, 2f, x + 14f, 8f, x, 14f)
    }
}

/** Flies to the right. */
internal fun DrawScope.brickHelicopter() {
    brick(4f, 40f, 2, Color(0xFFFFD60A), 11f)
    brick(26f, 40f, 2, Color(0xFFE63946), 11f)
    dot(9f, 40f, 9f, Color(0x55FFFFFF))
    dot(9f, 40f, 3f, Color(0xFF5B6478))
    brick(42f, 30f, 3, Color(0xFFE63946), 14f)
    box(72f, 32f, 22f, 26f, 8f, Color(0xFF9BE1FF))
    brick(42f, 44f, 3, Color(0xFF2F80ED), 14f)
    box(56f, 14f, 6f, 14f, 1f, Color(0xFF5B6478))
    box(18f, 11f, 82f, 5f, 2.5f, Color(0xFF5B6478))
    line(Color(0xFF5B6478), 3f) { moveTo(40f, 68f); lineTo(90f, 68f) }
    line(Color(0xFF5B6478), 3f) { moveTo(52f, 58f); lineTo(50f, 68f); moveTo(76f, 58f); lineTo(78f, 68f) }
}

// Camping

internal fun DrawScope.pine(color: Color) {
    box(45f, 84f, 10f, 18f, 2f, Color(0xFF4A3528))
    polygon(color, 50f, 2f, 74f, 40f, 26f, 40f)
    polygon(color, 50f, 20f, 82f, 64f, 18f, 64f)
    polygon(color, 50f, 42f, 90f, 90f, 10f, 90f)
}

internal fun DrawScope.tent() {
    polygon(Color(0xFFD1495B), 50f, 20f, 98f, 98f, 2f, 98f)
    polygon(Color(0xFFEDAE49), 50f, 20f, 66f, 98f, 34f, 98f)
    polygon(Color(0xFF5A2A1E), 50f, 44f, 61f, 98f, 39f, 98f)
    line(Color(0xFFF6E7CB), 2.5f) { moveTo(50f, 20f); lineTo(46f, 11f); moveTo(50f, 20f); lineTo(54f, 11f) }
}

internal fun DrawScope.campfireLogs() {
    dot(50f, 74f, 46f, Color(0x33FFB454))
    line(Color(0xFF8A5A3C), 11f) { moveTo(22f, 96f); lineTo(78f, 84f) }
    line(Color(0xFFA9734E), 11f) { moveTo(78f, 96f); lineTo(22f, 84f) }
}

internal fun DrawScope.flame() {
    shape(Color(0xFFFF6B35)) { moveTo(50f, 4f); cubicTo(58f, 32f, 88f, 42f, 78f, 72f); cubicTo(72f, 94f, 28f, 94f, 22f, 72f); cubicTo(16f, 52f, 34f, 50f, 36f, 34f); cubicTo(44f, 38f, 52f, 26f, 50f, 4f); close() }
    shape(Color(0xFFFFC93C)) { moveTo(52f, 36f); cubicTo(56f, 52f, 70f, 58f, 64f, 74f); cubicTo(58f, 88f, 38f, 88f, 35f, 74f); cubicTo(32f, 62f, 50f, 56f, 52f, 36f); close() }
}

internal fun DrawScope.shootingStar() {
    polygon(Color(0x66FFF3C4), 0f, 50f, 84f, 40f, 84f, 60f)
    star(86f, 50f, 14f, Color(0xFFFFF3C4))
}

// Rainbow

internal fun DrawScope.cloud(color: Color) {
    dot(28f, 62f, 18f, color)
    dot(50f, 48f, 25f, color)
    dot(74f, 60f, 20f, color)
    box(12f, 58f, 80f, 24f, 12f, color)
}

internal val RainbowColors = listOf(
    Color(0xFFFF6B8B), Color(0xFFFFA94D), Color(0xFFFFE066), Color(0xFF8CE99A), Color(0xFF74C0FC), Color(0xFFB197FC),
)

internal fun DrawScope.rainbow() = RainbowColors.forEachIndexed { i, color ->
    val r = 48f - i * 5f
    drawArc(color, 180f, 180f, false, Offset(50f - r, 54f - r), Size(r * 2, r * 2), style = Stroke(5.4f))
}

internal fun DrawScope.balloon() {
    line(Color(0xFF8D6E8A), 1.6f) { moveTo(38f, 62f); lineTo(43f, 82f); moveTo(62f, 62f); lineTo(57f, 82f) }
    dot(50f, 36f, 34f, Color(0xFFFF6FB1))
    oval(30f, 2f, 40f, 68f, Color(0xFFFFD45C))
    oval(41f, 2f, 18f, 68f, Color(0xFF7CC9FF))
    box(40f, 80f, 20f, 17f, 4f, Color(0xFFB9784F))
    box(38f, 78f, 24f, 6f, 3f, Color(0xFF8F5735))
}

internal fun DrawScope.lollipop(outer: Color, inner: Color) {
    box(47f, 48f, 6f, 56f, 3f, White)
    dot(50f, 32f, 29f, outer)
    drawArc(inner, 0f, 300f, false, Offset(31f, 13f), Size(38f, 38f), style = Stroke(7f, cap = StrokeCap.Round))
    dot(50f, 32f, 7f, inner)
}
