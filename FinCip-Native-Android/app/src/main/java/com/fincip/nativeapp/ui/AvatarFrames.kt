package com.fincip.nativeapp.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Avatar borders, Discord-style. Every one animates except "none", "solid" and "double". */
val AvatarFrames = listOf(
    "none" to "None", "solid" to "Solid", "gradient" to "Gradient", "rainbow" to "Rainbow", "neon" to "Neon",
    "dashed" to "Dashed", "double" to "Double gold", "orbit" to "Orbit", "flame" to "Flame", "aurora" to "Aurora",
    "crown" to "Crown", "sakura" to "Sakura"
)

/** Whole-profile effects drawn over the banner and the sidebar profile tab. */
val ProfileEffects = listOf(
    "none" to "None", "hearts" to "Hearts", "stars" to "Twinkle", "snow" to "Snow", "sakura" to "Sakura",
    "bubbles" to "Bubbles", "fireflies" to "Fireflies", "aurora" to "Aurora", "confetti" to "Confetti"
)

@Composable
private fun rememberLoop(ms: Int): Float {
    val t by rememberInfiniteTransition(label = "loop").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing), RepeatMode.Restart), label = "t")
    return t
}

/** Wraps [content] (the avatar picture) in the chosen frame. The outer size stays [size], the picture shrinks a little. */
@Composable
fun AvatarFrame(frame: String, size: Dp, modifier: Modifier = Modifier, content: @Composable (Dp) -> Unit) {
    if (frame == "none" || frame.isBlank()) { Box(modifier.size(size), contentAlignment = Alignment.Center) { content(size) }; return }
    val t = rememberLoop(if (frame == "rainbow" || frame == "aurora") 5000 else 3200)
    val primary = MaterialTheme.colorScheme.primary
    val inner = size * 0.78f
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) { drawFrame(frame, t, primary) }
        Box(Modifier.size(inner).clip(CircleShape), contentAlignment = Alignment.Center) { content(inner) }
        if (frame == "crown") Canvas(Modifier.size(size)) { drawCrown(this) }
    }
}

private val Rainbow = listOf(Color(0xFFFF5E5E), Color(0xFFFFC93C), Color(0xFF6DE06D), Color(0xFF42D6FF), Color(0xFF8E6BFF), Color(0xFFFF5ED8), Color(0xFFFF5E5E))

private fun DrawScope.drawFrame(frame: String, t: Float, primary: Color) {
    val s = size.minDimension
    val c = center
    val w = s * 0.07f
    val r = s * 0.44f
    val ring = Stroke(w, cap = StrokeCap.Round)
    fun spin(brush: List<Color>, deg: Float = 360f * t) = rotate(deg, c) { drawCircle(Brush.sweepGradient(brush, c), r, c, style = ring) }
    when (frame) {
        "solid" -> drawCircle(primary, r, c, style = ring)
        "gradient" -> spin(listOf(primary, Color(0xFFFF7AB6), Color(0xFFFFC93C), primary), 0f)
        "rainbow" -> spin(Rainbow)
        "neon" -> {
            val pulse = 0.55f + 0.45f * sin(t * 2 * PI.toFloat())
            val col = Color(0xFF39F5FF)
            drawCircle(col.copy(alpha = .10f * pulse), r, c, style = Stroke(w * 3.4f))
            drawCircle(col.copy(alpha = .22f * pulse), r, c, style = Stroke(w * 2.0f))
            drawCircle(Color(0xFFFF4FD8), r, c, style = Stroke(w * .75f))
            drawCircle(Color.White.copy(alpha = .9f), r, c, style = Stroke(w * .25f))
        }
        "dashed" -> {
            val dash = (2 * PI.toFloat() * r) / 16f
            drawCircle(primary, r, c, style = Stroke(w * .8f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash * .6f, dash * .4f), t * dash * 8)))
        }
        "double" -> {
            val gold = Brush.sweepGradient(listOf(Color(0xFFFFE08A), Color(0xFFC8921E), Color(0xFFFFF3B0), Color(0xFFC8921E), Color(0xFFFFE08A)), c)
            drawCircle(gold, r, c, style = Stroke(w * .55f))
            drawCircle(gold, r - w * 1.05f, c, style = Stroke(w * .55f))
        }
        "orbit" -> {
            drawCircle(primary.copy(alpha = .45f), r, c, style = Stroke(w * .45f))
            for (i in 0 until 3) {
                val a = (t + i / 3f) * 2 * PI.toFloat()
                val p = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
                drawCircle(primary.copy(alpha = .25f), w * 1.2f, p)
                drawCircle(Color.White, w * .55f, p)
                drawCircle(primary, w * .35f, p)
            }
        }
        "flame" -> {
            drawCircle(Brush.sweepGradient(listOf(Color(0xFFFF9F1C), Color(0xFFFF3D2E), Color(0xFFFFD23F), Color(0xFFFF9F1C)), c), r - w * .3f, c, style = Stroke(w * .9f))
            val n = 22
            for (i in 0 until n) {
                val a = i * 2 * PI.toFloat() / n
                val flick = 0.5f + 0.5f * sin(t * 2 * PI.toFloat() * 2 + i * 1.7f)
                val len = w * (1.2f + 1.9f * flick)
                val p = Path().apply {
                    val bx = c.x + cos(a) * (r + w * .2f); val by = c.y + sin(a) * (r + w * .2f)
                    val nx = -sin(a) * w * .55f; val ny = cos(a) * w * .55f
                    moveTo(bx + nx, by + ny); lineTo(c.x + cos(a) * (r + len), c.y + sin(a) * (r + len)); lineTo(bx - nx, by - ny); close()
                }
                drawPath(p, Brush.radialGradient(listOf(Color(0xFFFFE066), Color(0xFFFF5A1F)), c, s / 2f))
            }
        }
        "aurora" -> {
            val pulse = 0.6f + 0.4f * sin(t * 2 * PI.toFloat())
            drawCircle(Color(0xFF5CFFB0).copy(alpha = .16f * pulse), r, c, style = Stroke(w * 2.8f))
            spin(listOf(Color(0xFF5CFFB0), Color(0xFF4B8CFF), Color(0xFFB65CFF), Color(0xFF5CFFB0)), 360f * (1f - t))
        }
        "crown" -> drawCircle(Brush.sweepGradient(listOf(Color(0xFFFFE08A), Color(0xFFD99A1E), Color(0xFFFFF3B0), Color(0xFFD99A1E), Color(0xFFFFE08A)), c), r, c, style = Stroke(w * .8f))
        "sakura" -> {
            drawCircle(Color(0xFFFF9FC4), r, c, style = Stroke(w * .7f))
            for (i in 0 until 6) {
                val a = (t + i / 6f) * 2 * PI.toFloat()
                val p = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
                rotate(a * 57.3f + 90f, p) {
                    drawOval(Color(0xFFFFC2DA), Offset(p.x - w * .55f, p.y - w * .9f), androidx.compose.ui.geometry.Size(w * 1.1f, w * 1.8f))
                    drawCircle(Color(0xFFFF6FA5), w * .22f, p)
                }
            }
        }
    }
}

private fun drawCrown(scope: DrawScope) = with(scope) {
    val s = size.minDimension
    val cx = size.width / 2f
    val base = s * 0.115f
    val top = -s * 0.02f
    val wdt = s * 0.34f
    val p = Path().apply {
        moveTo(cx - wdt / 2, base); lineTo(cx - wdt / 2, top + s * .03f); lineTo(cx - wdt / 4, base - s * .03f)
        lineTo(cx, top); lineTo(cx + wdt / 4, base - s * .03f); lineTo(cx + wdt / 2, top + s * .03f); lineTo(cx + wdt / 2, base); close()
    }
    drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFE680), Color(0xFFE0A21B)), top, base))
    drawPath(p, Color(0xFF9A6A08), style = Stroke(s * .012f))
    listOf(cx - wdt / 2, cx, cx + wdt / 2).forEachIndexed { i, x -> drawCircle(if (i == 1) Color(0xFFFF4D6D) else Color(0xFF5CE1FF), s * .02f, Offset(x, if (i == 1) top else top + s * .03f)) }
}

/** Animated particles over [modifier]'s area. Put it in a Box on top of a banner. */
@Composable
fun ProfileFx(fx: String, modifier: Modifier = Modifier) {
    if (fx == "none" || fx.isBlank()) return
    val t = rememberLoop(if (fx == "aurora") 9000 else 14000)
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun rnd(i: Int, k: Int): Float { val x = sin((i * 12.9898f + k * 78.233f).toDouble()) * 43758.5453; return (x - kotlin.math.floor(x)).toFloat() }
        val u = minOf(w, h)
        when (fx) {
            "aurora" -> {
                val shift = t * w * 2
                drawRect(Brush.horizontalGradient(listOf(Color(0x555CFFB0), Color(0x554B8CFF), Color(0x55B65CFF), Color(0x555CFFB0), Color(0x554B8CFF)), startX = -w + shift % w, endX = w + shift % w, tileMode = androidx.compose.ui.graphics.TileMode.Mirror))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x33000000))))
            }
            "stars" -> for (i in 0 until 26) {
                val tw = 0.5f + 0.5f * sin(((t * 3 + rnd(i, 3)) * 2 * PI).toFloat())
                val sz = u * (0.012f + 0.025f * rnd(i, 4)) * (0.5f + tw)
                val p = Offset(rnd(i, 1) * w, rnd(i, 2) * h)
                val path = Path().apply { moveTo(p.x, p.y - sz * 2); lineTo(p.x + sz * .5f, p.y - sz * .5f); lineTo(p.x + sz * 2, p.y); lineTo(p.x + sz * .5f, p.y + sz * .5f); lineTo(p.x, p.y + sz * 2); lineTo(p.x - sz * .5f, p.y + sz * .5f); lineTo(p.x - sz * 2, p.y); lineTo(p.x - sz * .5f, p.y - sz * .5f); close() }
                drawPath(path, Color.White.copy(alpha = .35f + .6f * tw))
            }
            "fireflies" -> for (i in 0 until 18) {
                val a = (t * 2 + rnd(i, 5)) * 2 * PI.toFloat()
                val p = Offset((rnd(i, 1) + .06f * sin(a)) * w, (rnd(i, 2) + .08f * cos(a * 1.3f)) * h)
                val glow = 0.4f + 0.6f * sin(a * 2f).let { it * it }
                drawCircle(Color(0xFFFFF29A).copy(alpha = .18f * glow), u * .05f, p)
                drawCircle(Color(0xFFFFF29A).copy(alpha = .9f * glow), u * .012f, p)
            }
            "bubbles" -> for (i in 0 until 16) {
                val sp = 1f + rnd(i, 3)
                val y = h * (1f - ((t * sp + rnd(i, 2)) % 1f))
                val x = (rnd(i, 1) + .03f * sin(((t * 4 + i) * 2 * PI).toFloat())) * w
                val r = u * (.03f + .05f * rnd(i, 4))
                drawCircle(Color.White.copy(alpha = .14f), r, Offset(x, y))
                drawCircle(Color.White.copy(alpha = .6f), r, Offset(x, y), style = Stroke(1.5f))
            }
            "snow" -> for (i in 0 until 34) {
                val sp = 1f + 2 * rnd(i, 3)
                val y = h * (((t * sp) + rnd(i, 2)) % 1f)
                val x = (rnd(i, 1) + .02f * sin(((t * 6 + i) * 2 * PI).toFloat())) * w
                drawCircle(Color.White.copy(alpha = .55f + .4f * rnd(i, 5)), u * (.008f + .016f * rnd(i, 4)), Offset(x, y))
            }
            "confetti" -> for (i in 0 until 30) {
                val sp = 1f + 2 * rnd(i, 3)
                val y = h * (((t * sp) + rnd(i, 2)) % 1f)
                val x = (rnd(i, 1) + .03f * sin(((t * 5 + i) * 2 * PI).toFloat())) * w
                val col = Rainbow[i % 6]
                rotate(t * 720f * sp + i * 40f, Offset(x, y)) { drawRect(col, Offset(x - u * .012f, y - u * .02f), androidx.compose.ui.geometry.Size(u * .024f, u * .04f)) }
            }
            "hearts", "sakura" -> {
                val paint = android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER }
                val glyphs = if (fx == "hearts") listOf("💖", "💗", "💕") else listOf("🌸")
                for (i in 0 until 16) {
                    val sp = 1f + rnd(i, 3)
                    val prog = ((t * sp) + rnd(i, 2)) % 1f
                    val y = if (fx == "hearts") h * (1.1f - prog * 1.2f) else h * (prog * 1.2f - .1f)
                    val x = (rnd(i, 1) + .04f * sin(((t * 4 + i) * 2 * PI).toFloat())) * w
                    paint.textSize = u * (.05f + .05f * rnd(i, 4))
                    paint.alpha = (200 * (1f - kotlin.math.abs(prog - .5f) * 1.2f).coerceIn(.2f, 1f)).toInt()
                    drawContext.canvas.nativeCanvas.drawText(glyphs[i % glyphs.size], x, y, paint)
                }
            }
        }
    }
}
