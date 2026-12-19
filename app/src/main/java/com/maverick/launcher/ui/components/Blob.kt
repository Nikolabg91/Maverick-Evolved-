package com.maverick.launcher.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

const val TAU = (2 * PI).toFloat()

/** Neutralni (tamno sivi) sjaj fokusa: elementi nemaju obojene highlight-e. */
val FocusGrey = Color(0xFF5C6068)
private const val PI_F = PI.toFloat()

/**
 * Organski oblik mehurica: blaga, staticna nepravilnost (uvek ista za isti seed)
 * + prolazno "drmanje" cija se jacina zadaje spolja.
 */
class BlobGeometry(seed: Int, private val irregularity: Float = 0.06f) {
    private val random = Random(seed)
    private val basePhase = FloatArray(3) { random.nextFloat() * TAU }
    private val wobblePhase = FloatArray(3) { random.nextFloat() * TAU }

    /** Pomeraj ivice ka spolja, kao deo poluprecnika. */
    fun offset(theta: Float, time: Float, wobble: Float): Float {
        var o = irregularity * (
            0.55f * sin(2f * theta + basePhase[0]) +
                0.30f * sin(3f * theta + basePhase[1]) +
                0.15f * sin(5f * theta + basePhase[2])
            )
        if (wobble != 0f) {
            o += wobble * (
                0.50f * sin(2f * theta + 17f * time + wobblePhase[0]) +
                    0.33f * sin(3f * theta - 23f * time + wobblePhase[1]) +
                    0.17f * sin(5f * theta + 29f * time + wobblePhase[2])
                )
        }
        return o
    }
}

/**
 * Gradi zatvorenu glatku putanju oblika "stadion" (pilula; krug kad je halfW == halfH)
 * cija se ivica moze pomerati po normali. Ponovo koristi iste nizove da ne alocira po frejmu.
 */
class OutlineBuilder(private val samples: Int) {
    val path = Path()
    private val xs = FloatArray(samples)
    private val ys = FloatArray(samples)

    fun stadium(cx: Float, cy: Float, halfW: Float, halfH: Float, offset: ((Float) -> Float)? = null): Path {
        val b = min(halfW, halfH)
        val st = max(halfW - halfH, 0f)
        val total = 4f * st + 2f * PI_F * b
        for (i in 0 until samples) {
            val u = i.toFloat() / samples
            var s = u * total
            var px: Float; var py: Float; var nx: Float; var ny: Float
            if (s < 2f * st) {
                px = -st + s; py = -b; nx = 0f; ny = -1f
            } else {
                s -= 2f * st
                if (s < PI_F * b) {
                    val phi = -PI_F / 2f + s / b
                    nx = cos(phi); ny = sin(phi); px = st + b * nx; py = b * ny
                } else {
                    s -= PI_F * b
                    if (s < 2f * st) {
                        px = st - s; py = b; nx = 0f; ny = 1f
                    } else {
                        s -= 2f * st
                        val phi = PI_F / 2f + s / b
                        nx = cos(phi); ny = sin(phi); px = -st + b * nx; py = b * ny
                    }
                }
            }
            val d = (offset?.invoke(u * TAU) ?: 0f) * b
            xs[i] = cx + px + nx * d
            ys[i] = cy + py + ny * d
        }
        return smoothClosed()
    }

    /** Proizvoljan zatvoren oblik: [fill] upisuje [samples] tacaka (x, y) redom po obodu. */
    fun custom(fill: (xs: FloatArray, ys: FloatArray) -> Unit): Path {
        fill(xs, ys)
        return smoothClosed()
    }

    /** Catmull-Rom kroz sve tacke -> kubni Bezier. */
    private fun smoothClosed(): Path {
        val n = samples
        path.reset()
        path.moveTo(xs[0], ys[0])
        for (i in 0 until n) {
            val i0 = (i - 1 + n) % n
            val i2 = (i + 1) % n
            val i3 = (i + 2) % n
            path.cubicTo(
                xs[i] + (xs[i2] - xs[i0]) / 6f, ys[i] + (ys[i2] - ys[i0]) / 6f,
                xs[i2] - (xs[i3] - xs[i]) / 6f, ys[i2] - (ys[i3] - ys[i]) / 6f,
                xs[i2], ys[i2],
            )
        }
        path.close()
        return path
    }
}

/** Crta "staklo": telo, unutrasnji obojeni sjaj, ivicu i odsjaje. */
fun DrawScope.drawGlass(
    path: Path,
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    tint: Color,
    highlight: Float,
    baseFill: Color = Color.Transparent,
    /** false za plocice (zaobljeni pravougaonik): bez kruznih odsjaja. */
    round: Boolean = true,
    /** Sivi sjaj uz ivicu pri fokusu (iskljucen za veliki mehur, gde bi zasivio ceo oblik). */
    innerGlow: Boolean = true,
    /** Deo ivice koji se ne crta (spoj sa tecnoscu izmedju mehurica). */
    strokeCut: Path? = null,
) {
    val r = max(rx, ry)
    if (baseFill.alpha > 0f) drawPath(path, baseFill)
    drawPath(
        path,
        Brush.radialGradient(
            0f to Color.White.copy(alpha = 0.14f),
            0.55f to Color.White.copy(alpha = 0.05f),
            1f to Color.White.copy(alpha = 0.03f),
            center = Offset(cx - 0.3f * rx, cy - 0.35f * ry),
            radius = r * 1.5f,
        ),
    )
    if (innerGlow && highlight > 0.01f) {
        drawPath(
            path,
            Brush.radialGradient(
                0.6f to Color.Transparent,
                1f to FocusGrey.copy(alpha = 0.30f * highlight),
                center = Offset(cx, cy),
                radius = r * 1.05f,
            ),
        )
    }
    // ivica
    if (strokeCut != null) {
        clipPath(strokeCut, androidx.compose.ui.graphics.ClipOp.Difference) { rim(path, cx, cy, rx, ry, highlight) }
    } else rim(path, cx, cy, rx, ry, highlight)
    // gornji levi odsjaj (samo za okrugle oblike; na siroj piluli izgleda kao crta)
    if (round && rx / ry < 1.3f) drawOval(
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
            startY = cy - 0.82f * ry,
            endY = cy - 0.56f * ry,
        ),
        topLeft = Offset(cx - 0.62f * rx, cy - 0.82f * ry),
        size = Size(0.44f * rx, 0.24f * ry),
    )
}

private fun DrawScope.rim(path: Path, cx: Float, cy: Float, rx: Float, ry: Float, highlight: Float) {
    drawPath(
        path,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.55f + 0.25f * highlight),
            0.5f to Color.White.copy(alpha = 0.08f),
            1f to Color.White.copy(alpha = 0.30f + 0.2f * highlight),
            start = Offset(cx - rx, cy - ry),
            end = Offset(cx + rx, cy + ry),
        ),
        style = Stroke(width = 1.5f * density),
    )
}
