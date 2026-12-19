package com.maverick.launcher.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Samo za screenshot testove: zamrzni animaciju (vrtlog trake) na ovom napretku 0..1. */
val LocalAnimPreview = staticCompositionLocalOf<Float?> { null }

private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t

/**
 * Vrtlog: iz strelice ([originY]) se mirno zavrti beli portal, nabubri u krug i glatko
 * se razvuce u traku. [p] = 0..1. Samo belo, bez varnica, dva tanka kraka koja se utope.
 */
fun DrawScope.drawSwirlDock(p: Float, originY: Float, outline: OutlineBuilder) {
    if (p <= 0.001f) return
    val w = size.width / 2f
    val h = size.height / 2f
    val cx = center.x
    val open = smoothstep(0f, 0.4f, p)
    val travel = smoothstep(0f, 0.45f, p)
    val cy = originY + (center.y - originY) * travel
    val halfH = (h * open).coerceAtLeast(2f * density)
    val sq = smoothstep(0.3f, 0.95f, p)
    val halfW = if (sq <= 0f) halfH else maxOf(halfH, h + (w - h) * sq)
    val spin = 3f * PI.toFloat() * (1f - (1f - p).let { it * it * it })
    val swirl = smoothstep(0f, 0.2f, p) * (1f - smoothstep(0.45f, 0.9f, p))

    val body = outline.stadium(cx, cy, halfW, halfH)
    drawGlass(body, cx, cy, halfW, halfH, Color.White, 0f, baseFill = Color(0xFF0B111B).copy(alpha = 0.55f))
    if (swirl > 0.01f) {
        drawPath(
            body,
            Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.14f * swirl),
                1f to Color.Transparent,
                center = Offset(cx, cy), radius = halfW.coerceAtLeast(1f),
            ),
        )
        clipPath(body) {
            val stretch = halfW / halfH
            val arm = Path()
            for (k in 0 until 2) {
                arm.reset()
                for (j in 0..32) {
                    val t = j / 32f
                    val rr = halfH * (0.15f + 0.8f * t)
                    val a = spin + k * PI.toFloat() + t * 2.4f
                    val x = cx + cos(a) * rr * stretch
                    val y = cy + sin(a) * rr
                    if (j == 0) arm.moveTo(x, y) else arm.lineTo(x, y)
                }
                drawPath(
                    arm,
                    Brush.radialGradient(
                        0f to Color.Transparent,
                        0.3f to Color.White.copy(alpha = 0.12f * swirl),
                        1f to Color.White.copy(alpha = 0.38f * swirl),
                        center = Offset(cx, cy), radius = halfW.coerceAtLeast(1f),
                    ),
                    style = Stroke(width = 1.1f * density, cap = StrokeCap.Round),
                )
            }
        }
    }
}
