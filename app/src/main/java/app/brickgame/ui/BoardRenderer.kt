package app.brickgame.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import app.brickgame.game.BrickEngine
import app.brickgame.game.PaddleShape
import app.brickgame.game.Phase
import app.brickgame.game.World

private val DangerRed = Color(0xFFFF5252)
private const val DANGER_WARN_DISTANCE = 450f

/** The paddle in its current shape; [grow] (world units) fattens it for the Wide glow. */
private fun DrawScope.drawPaddle(e: BrickEngine, s: Float, color: Color, grow: Float) {
    val half = e.paddleWidth / 2
    val h = World.PADDLE_H
    val cx = e.paddleX
    val cy = e.paddleY
    when (e.paddleShape) {
        PaddleShape.CLASSIC -> drawRoundRect(
            color,
            Offset((cx - half - grow) * s, (cy - h / 2 - grow) * s),
            Size((half * 2 + grow * 2) * s, (h + grow * 2) * s),
            CornerRadius((h / 2 + grow) * s),
        )
        PaddleShape.SPLIT -> {
            val segment = half - e.splitGap / 2
            for (left in floatArrayOf(cx - half, cx + e.splitGap / 2)) {
                drawRoundRect(
                    color,
                    Offset((left - grow) * s, (cy - h / 2 - grow) * s),
                    Size((segment + grow * 2) * s, (h + grow * 2) * s),
                    CornerRadius((h / 2 + grow) * s),
                )
            }
        }
        PaddleShape.ARC, PaddleShape.CHEVRON -> {
            // A thick rounded stroke along the paddle's centre line, which follows its top surface.
            val x0 = cx - half + h / 2
            val x1 = cx + half - h / 2
            val edge = (x1 - cx) / half
            val path = Path()
            if (e.paddleShape == PaddleShape.ARC) {
                val endY = cy + BrickEngine.ARC_SAG * edge * edge
                path.moveTo(x0 * s, endY * s)
                path.quadraticTo(cx * s, (2 * cy - endY) * s, x1 * s, endY * s)
            } else {
                val endY = cy - BrickEngine.CHEVRON_RISE * (1f - edge)
                path.moveTo(x0 * s, endY * s)
                path.lineTo(cx * s, (cy - BrickEngine.CHEVRON_RISE) * s)
                path.lineTo(x1 * s, endY * s)
            }
            drawPath(
                path,
                color,
                style = Stroke(width = (h + grow * 2) * s, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}

/** Draws one frame of the board. World units are scaled so the board is exactly as wide as the canvas. */
fun DrawScope.drawGame(
    e: BrickEngine,
    measurer: TextMeasurer,
    pointsStyle: TextStyle,
    capsuleStyle: TextStyle,
) {
    val s = size.width / World.WIDTH

    // Bricks
    val corner = CornerRadius(7f * s)
    for (b in e.bricks) {
        if (!b.alive) continue
        val tl = Offset(b.x * s, b.y * s)
        val sz = Size(b.w * s, b.h * s)
        var color = Palette.row(b.row)
        if (b.flash > 0f) color = lerp(color, Color.White, (b.flash / BrickEngine.FLASH_TIME) * 0.7f)
        drawRoundRect(color, tl, sz, corner)
        if (b.maxHp > 1) {
            // Tough bricks: a shine line on top, darker as they crack, one dot per hit left.
            val damage = (b.maxHp - b.hp).toFloat() / b.maxHp
            drawRoundRect(Color.Black.copy(alpha = 0.06f + 0.3f * damage), tl, sz, corner)
            drawRoundRect(
                Color.White.copy(alpha = 0.3f),
                Offset(tl.x + 7f * s, tl.y + 5f * s),
                Size(sz.width - 14f * s, 4.5f * s),
                CornerRadius(2.5f * s),
            )
            val gap = 12f * s
            val cy = tl.y + sz.height / 2 + 3f * s
            val startX = tl.x + sz.width / 2 - (b.hp - 1) * gap / 2
            for (i in 0 until b.hp) {
                drawCircle(Color.Black.copy(alpha = 0.4f), 3.6f * s, Offset(startX + i * gap, cy))
            }
        }
    }

    // Thumb strip under the paddle: drag here so your finger never covers the paddle.
    val zoneTop = (e.paddleY + World.THUMB_ZONE_GAP) * s
    if (zoneTop < size.height) {
        drawRect(Color.White.copy(alpha = 0.025f), Offset(0f, zoneTop), Size(size.width, size.height - zoneTop))
        drawLine(
            Color.White.copy(alpha = 0.07f),
            Offset(24f * s, zoneTop),
            Offset(size.width - 24f * s, zoneTop),
            strokeWidth = 2f * s,
        )
        val label = measurer.measure("‹   drag here   ›", pointsStyle)
        drawText(
            label,
            topLeft = Offset(
                (size.width - label.size.width) / 2f,
                zoneTop + (size.height - zoneTop - label.size.height) / 2f,
            ),
            alpha = 0.22f,
        )
    }

    // Red line the creeping wall must not reach (level 5+); brighter as the wall gets close.
    if (e.creeping) {
        val gapLeft = e.dangerY - e.lowestBrickBottom()
        val closeness = (1f - gapLeft / DANGER_WARN_DISTANCE).coerceIn(0f, 1f)
        val y = e.dangerY * s
        drawLine(
            DangerRed.copy(alpha = 0.3f + 0.6f * closeness),
            Offset(16f * s, y),
            Offset(size.width - 16f * s, y),
            strokeWidth = (2.5f + 2f * closeness) * s,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f * s, 12f * s)),
        )
    }

    // Aim line before launch
    if (e.phase == Phase.READY && !e.paused) {
        val n = e.aimPointCount
        for (i in 0 until n) {
            val alpha = 0.1f + 0.7f * (1f - i.toFloat() / n)
            drawCircle(
                Color.White.copy(alpha = alpha),
                4.5f * s,
                Offset(e.aimPoints[i * 2] * s, e.aimPoints[i * 2 + 1] * s),
            )
        }
    }

    // Brick crumbs
    for (p in e.particles) {
        val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
        drawRect(
            Palette.row(p.row).copy(alpha = alpha),
            Offset((p.x - p.size / 2) * s, (p.y - p.size / 2) * s),
            Size(p.size * s, p.size * s),
        )
    }

    // Falling power-ups
    for (c in e.capsules) {
        val color = Palette.powerUp(c.type)
        val w = World.CAPSULE_W * s
        val h = World.CAPSULE_H * s
        val tl = Offset(c.x * s - w / 2, c.y * s - h / 2)
        val glow = 5f * s
        drawRoundRect(
            color.copy(alpha = 0.3f),
            Offset(tl.x - glow, tl.y - glow),
            Size(w + glow * 2, h + glow * 2),
            CornerRadius(h / 2 + glow),
        )
        drawRoundRect(color, tl, Size(w, h), CornerRadius(h / 2))
        val label = measurer.measure(Palette.letter(c.type), capsuleStyle)
        drawText(label, topLeft = Offset(c.x * s - label.size.width / 2f, c.y * s - label.size.height / 2f))
    }

    // Paddle (its shape changes as the levels get harder)
    if (e.wideTime > 0f) drawPaddle(e, s, Palette.Paddle.copy(alpha = 0.25f), grow = 6f)
    drawPaddle(e, s, Palette.Paddle, grow = 0f)

    // Balls
    val fire = e.fireTime > 0f
    val slow = e.slowTime > 0f
    val r = World.BALL_R * s
    for (b in e.balls) {
        val c = Offset(b.x * s, b.y * s)
        when {
            fire -> {
                drawCircle(Palette.Fire.copy(alpha = 0.3f), r * 2f, c)
                drawCircle(Palette.Fire, r, c)
            }
            slow -> {
                drawCircle(Palette.powerUp(app.brickgame.game.PowerUp.SLOW).copy(alpha = 0.3f), r * 1.8f, c)
                drawCircle(Palette.Ball, r, c)
            }
            else -> {
                drawCircle(Color.White.copy(alpha = 0.07f), r * 1.8f, c)
                drawCircle(Palette.Ball, r, c)
            }
        }
    }

    // Points popping up
    for (t in e.texts) {
        val alpha = (t.life / t.maxLife).coerceIn(0f, 1f)
        val layout = measurer.measure(t.text, pointsStyle)
        drawText(
            layout,
            topLeft = Offset(t.x * s - layout.size.width / 2f, t.y * s - layout.size.height / 2f),
            alpha = alpha,
        )
    }
}
