package com.maverick.launcher.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.maverick.launcher.data.GradientPreset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Boja pozadine na visini zaglavlja (za meki prelaz liste ispod zaglavlja). */
val LocalHeaderBackground = staticCompositionLocalOf { Color(0xFF1A1C1F) }

fun GradientPreset.headerColor(): Color = lerp(Color(top), Color(bottom), 0.2f)

/**
 * Staticna tamna pozadina izabranog gradijenta sa par mekih belih odsjaja.
 * Cetke se prave jednom po velicini (drawWithCache), pa crtanje skoro nista ne kosta.
 */
fun Modifier.launcherBackground(preset: GradientPreset = GradientPreset.COCOA): Modifier =
    if (preset == GradientPreset.CYBER) cyberBackground() else drawWithCache {
    val w = size.width
    val h = size.height
    val base = Brush.verticalGradient(listOf(Color(preset.top), Color(preset.bottom)))
    fun glow(alpha: Float, center: Offset, radius: Float) =
        Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.Transparent), center = center, radius = radius)
    val g1 = glow(0.06f, Offset(w * 0.15f, h * 0.05f), w * 0.55f)
    val g2 = glow(0.04f, Offset(w * 0.85f, h * 0.35f), w * 0.40f)
    onDrawBehind {
        drawRect(base)
        drawRect(g1)
        drawRect(g2)
    }
}

/**
 * Pozadina teme Neon: grafitni radijalni gradijent, blag cyan sjaj gore levo i magenta dole desno,
 * fina mreza (svaka 4. linija malo jaca) koja se gubi ka ivicama. Sve staticno, keširano po velicini.
 */
private fun Modifier.cyberBackground(): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val base = Brush.radialGradient(
        0f to Color(0xFF1E2126), 0.6f to Color(0xFF121417), 1f to Color(0xFF0B0C0E),
        center = Offset(w * 0.5f, h * 0.45f), radius = maxOf(w, h) * 0.75f,
    )
    val cyan = Brush.radialGradient(listOf(Color(0xFF3EE8FF).copy(alpha = 0.085f), Color.Transparent), center = Offset(w * 0.16f, 0f), radius = w * 0.6f)
    val mag = Brush.radialGradient(listOf(Color(0xFFFF3DF0).copy(alpha = 0.07f), Color.Transparent), center = Offset(w * 0.86f, h), radius = w * 0.6f)
    val step = 24.dp.toPx()
    val minor = androidx.compose.ui.graphics.Path()
    val major = androidx.compose.ui.graphics.Path()
    val cx = w / 2f
    val cy = h / 2f
    // Mreza simetricna oko centra ekrana (linija prolazi tacno kroz centar).
    var i = 0
    var x = cx - (cx / step).toInt() * step
    while (x <= w) { val p = if (Math.round((x - cx) / step) % 4 == 0) major else minor; p.moveTo(x, 0f); p.lineTo(x, h); x += step; i++ }
    var y = cy - (cy / step).toInt() * step
    while (y <= h) { val p = if (Math.round((y - cy) / step) % 4 == 0) major else minor; p.moveTo(0f, y); p.lineTo(w, y); y += step }
    val fade = { a: Float -> Brush.radialGradient(0f to Color.White.copy(alpha = a), 0.55f to Color.White.copy(alpha = a * 0.6f), 1f to Color.Transparent, center = Offset(cx, cy), radius = maxOf(w, h) * 0.62f) }
    val minorBrush = fade(0.028f)
    val majorBrush = fade(0.05f)
    val px = androidx.compose.ui.graphics.drawscope.Stroke(1f)
    onDrawBehind {
        drawRect(base)
        drawRect(cyan)
        drawRect(mag)
        drawPath(minor, minorBrush, style = px)
        drawPath(major, majorBrush, style = px)
    }
}

/**
 * Meki prelaz na vrhu liste: sadrzaj koji ode gore postepeno postaje providan (alfa maska),
 * pa se kroz njega vidi prava pozadina – bez "odsecene" ivice ispod zaglavlja, za svaki gradijent.
 */
@Suppress("UNUSED_PARAMETER")
fun Modifier.topFade(color: Color, height: Dp = 40.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val heightPx = height.toPx()
        val mask = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, startY = 0f, endY = heightPx)
        onDrawWithContent {
            drawContent()
            drawRect(mask, size = size.copy(height = heightPx), blendMode = BlendMode.DstIn)
        }
    }
