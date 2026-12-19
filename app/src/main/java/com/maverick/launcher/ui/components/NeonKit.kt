package com.maverick.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Tema "Neon" (cyber): tamni neumorfni paneli sa zakosenim uglovima, neonski uglovi
 * (cyan levo, magenta desno) i linijske neonske ikonice. Sjaj se crta slojevima poteza
 * (bez blur-a), pa je jeftin i ostar i na slabijem GPU-u.
 */
object Neon {
    val Cyan = Color(0xFF3EE8FF)
    val Blue = Color(0xFF5B8CFF)
    val Orange = Color(0xFFFF8A3D)
    val Pink = Color(0xFFFF4FA3)
    val Purple = Color(0xFFB46BFF)
    val Magenta = Color(0xFFFF3DF0)
    val BodyTop = Color(0xFF45484F)
    val BodyMid = Color(0xFF2C2F35)
    val BodyBottom = Color(0xFF1B1D21)
    val Dim = Color(0xFF8A909C)

    /** Boja po kljucu (sekcija / dugme trake). */
    fun forKey(key: String): Color = when (key) {
        "tv", "home" -> Cyan
        "media" -> Orange
        "music" -> Pink
        "settings" -> Orange
        "optimize" -> Cyan
        "apps" -> Blue
        else -> Purple
    }

    /** Linijske ikonice (24x24, kao u mockup-u). */
    object Icons {
        const val TV = "M4 4h16a1.5 1.5 0 0 1 1.5 1.5v10A1.5 1.5 0 0 1 20 17H4a1.5 1.5 0 0 1-1.5-1.5v-10A1.5 1.5 0 0 1 4 4z M10 8.2v5.6l4.6-2.8z M8 21h8 M12 17v4"
        const val CLAP = "M3 10h18v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1z M3 10l-0.6-3.4a1 1 0 0 1 0.8-1.2l15.6-2.7a1 1 0 0 1 1.2 0.8L20.6 7z M7.5 4.6l2.6 3.6 M12.4 3.8l2.6 3.6"
        const val WAVE = "M2.5 12h1.5 M6 9v6 M9 6v12 M12 3v18 M15 7v10 M18 10v4 M20.5 12h1"
        const val GRID = "M3 3h4.5v4.5H3z M9.75 3h4.5v4.5h-4.5z M16.5 3H21v4.5h-4.5z M3 9.75h4.5v4.5H3z M9.75 9.75h4.5v4.5h-4.5z M16.5 9.75H21v4.5h-4.5z M3 16.5h4.5V21H3z M9.75 16.5h4.5V21h-4.5z M16.5 16.5H21V21h-4.5z"
        const val HOME = "M3 11l9-7 9 7 M5 9.5V20h14V9.5 M10 20v-5h4v5"
        const val GEAR = "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z M12 2.5v3 M12 18.5v3 M2.5 12h3 M18.5 12h3 M5.3 5.3l2.1 2.1 M16.6 16.6l2.1 2.1 M5.3 18.7l2.1-2.1 M16.6 7.4l2.1-2.1"
        const val BOLT = "M13 2L4 14h7l-1 8 9-12h-7z"
        const val SEARCH = "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z M20 20l-4-4"

        fun forKey(key: String): String? = when (key) {
            "tv" -> TV
            "home" -> HOME
            "media" -> CLAP
            "music" -> WAVE
            "settings" -> GEAR
            "optimize" -> BOLT
            "apps" -> GRID
            else -> null
        }
    }
}

/** Putanje koje se ponovo koriste (bez alokacija pri svakom crtanju). */
class NeonPaths {
    val body = Path()
    val inner = Path()
    val left = Path()
    val right = Path()
    val extra = Path()
}

/** Osmougao sa zakosenim uglovima. */
fun Path.chamfer(l: Float, t: Float, r: Float, b: Float, c: Float): Path {
    reset()
    moveTo(l + c, t); lineTo(r - c, t); lineTo(r, t + c); lineTo(r, b - c)
    lineTo(r - c, b); lineTo(l + c, b); lineTo(l, b - c); lineTo(l, t + c); close()
    return this
}

/** Traka sa siljatim krajevima (kao na referenci). */
fun Path.hexBar(l: Float, t: Float, r: Float, b: Float, c: Float): Path {
    reset()
    val m = (t + b) / 2f
    moveTo(l + c, t); lineTo(r - c, t); lineTo(r, m); lineTo(r - c, b); lineTo(l + c, b); lineTo(l, m); close()
    return this
}

/** Neonski potez: siroki slab sjaj + uzi jaci + jezgro + belo "uzareno" srce. */
fun DrawScope.neonStroke(path: Path, color: Color, alpha: Float, width: Float) {
    if (alpha <= 0.003f) return
    fun st(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(path, color.copy(alpha = 0.09f * alpha), style = st(width * 5.5f))
    drawPath(path, color.copy(alpha = 0.22f * alpha), style = st(width * 2.6f))
    drawPath(path, color.copy(alpha = alpha), style = st(width))
    drawPath(path, Color.White.copy(alpha = 0.5f * alpha), style = st(width * 0.38f))
}

fun DrawScope.neonCircle(center: Offset, radius: Float, color: Color, alpha: Float, width: Float) {
    if (alpha <= 0.003f) return
    drawCircle(color.copy(alpha = 0.09f * alpha), radius, center, style = Stroke(width * 5.5f))
    drawCircle(color.copy(alpha = 0.22f * alpha), radius, center, style = Stroke(width * 2.6f))
    drawCircle(color.copy(alpha = alpha), radius, center, style = Stroke(width))
    drawCircle(Color.White.copy(alpha = 0.5f * alpha), radius, center, style = Stroke(width * 0.38f))
}

/** Telo panela: meka senka ispod, metalni gradijent, svetla gornja ivica, tamna unutrasnja linija. */
fun DrawScope.neonBody(body: Path, inner: Path?, top: Float, bottom: Float) {
    val d = density
    translate(0f, 4f * d) { drawPath(body, Color.Black.copy(alpha = 0.22f)) }
    translate(0f, 9f * d) { drawPath(body, Color.Black.copy(alpha = 0.12f)) }
    translate(0f, 15f * d) { drawPath(body, Color.Black.copy(alpha = 0.06f)) }
    drawPath(body, Brush.verticalGradient(0f to Neon.BodyTop, 0.45f to Neon.BodyMid, 1f to Neon.BodyBottom, startY = top, endY = bottom))
    drawPath(
        body,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.02f)), startY = top, endY = bottom),
        style = Stroke(1.2f * d),
    )
    if (inner != null) drawPath(inner, Color.Black.copy(alpha = 0.42f), style = Stroke(1f * d))
}

/**
 * Zakoseni panel preko cele velicine + neonski uglovi (vidljivi koliko je [focus]).
 * Uglovi su malo odmaknuti od tela (kao na referenci).
 */
fun DrawScope.drawNeonPanel(
    paths: NeonPaths,
    size: Size,
    chamfer: Float,
    focus: Float,
    left: Color = Neon.Cyan,
    right: Color = Neon.Magenta,
    inset: Float = 0f,
    strokeWidth: Float = 2.2f * density,
) {
    val l = inset
    val t = inset
    val r = size.width - inset
    val b = size.height - inset
    val c = chamfer.coerceAtMost(minOf(r - l, b - t) / 2f)
    paths.body.chamfer(l, t, r, b, c)
    val ii = 5f * density
    val inner = if (c > ii * 1.5f) paths.inner.chamfer(l + ii, t + ii, r - ii, b - ii, c - ii * 0.6f) else null
    neonBody(paths.body, inner, t, b)
    if (focus <= 0.003f) return
    val g = 4f * density
    val k = c + g * 0.4f
    val x0 = l - g; val y0 = t - g; val x1 = r + g; val y1 = b + g
    val seg = ((r - l) * 0.24f).coerceAtMost(70f * density)
    paths.left.apply {
        reset()
        moveTo(x0 + k + seg, y0); lineTo(x0 + k, y0); lineTo(x0, y0 + k); lineTo(x0, y1 - k); lineTo(x0 + k, y1); lineTo(x0 + k + seg * 0.5f, y1)
    }
    paths.right.apply {
        reset()
        moveTo(x1 - k - seg, y1); lineTo(x1 - k, y1); lineTo(x1, y1 - k); lineTo(x1, y0 + k); lineTo(x1 - k, y0); lineTo(x1 - k - seg * 0.5f, y0)
    }
    neonStroke(paths.left, left, focus, strokeWidth)
    neonStroke(paths.right, right, focus, strokeWidth)
}

/**
 * "Paljenje" neona pri fokusu: brzo, sa dva kratka treptaja (~240 ms), gasi se za 110 ms.
 * U screenshot testovima odmah puna vrednost.
 */
@Composable
fun rememberNeonIgnite(on: Boolean): State<Float> {
    val inspection = LocalInspectionMode.current
    val a = remember { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(on) {
        if (inspection) { a.snapTo(if (on) 1f else 0f); return@LaunchedEffect }
        if (on) {
            a.animateTo(1f, keyframes {
                durationMillis = 240
                0f at 0
                1f at 35
                0.35f at 70
                1f at 105
                0.65f at 140
                1f at 180
            })
        } else {
            a.animateTo(0f, tween(110))
        }
    }
    return a.asState()
}

private val parsedIcons = HashMap<String, Path>()

private fun iconPath(data: String): Path = parsedIcons.getOrPut(data) { PathParser().parsePathString(data).toPath() }

/** Linijska neonska ikonica (sjaj slojevima poteza). [glow] 0..1 pojacava sjaj. */
@Composable
fun NeonIcon(data: String, color: Color, size: Dp, modifier: Modifier = Modifier, glow: () -> Float = { 1f }, stroke: Float = 1.9f) {
    Box(
        modifier.size(size).drawWithCache {
            val s = this.size.minDimension / 24f
            val m = android.graphics.Matrix().apply { setScale(s, s) }
            val p = android.graphics.Path(iconPath(data).asAndroidPath()).apply { transform(m) }.asComposePath()
            val w = stroke * s
            onDrawBehind {
                val gl = glow()
                drawPath(p, color.copy(alpha = 0.07f * (0.5f + gl)), style = Stroke(w * 3.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(p, color.copy(alpha = 0.22f * (0.4f + 0.6f * gl)), style = Stroke(w * 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(p, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(p, Color.White.copy(alpha = 0.35f + 0.25f * gl), style = Stroke(w * 0.36f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        },
    )
}
