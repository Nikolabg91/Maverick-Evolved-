package com.maverick.remote

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pozadina: mirna, skoro crna, sa jednim jedva vidljivim svetlom pri vrhu. */
fun Modifier.remoteBackground(): Modifier = drawBehind {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1A1C1F), Color(0xFF111214), Color(0xFF0C0D0E))))
    val c = Offset(size.width * 0.5f, -size.height * 0.05f)
    drawCircle(Brush.radialGradient(listOf(Color(0x14FFFFFF), Color.Transparent), center = c, radius = size.width * 1.1f), radius = size.width * 1.1f, center = c)
}

/** Povrsina tastera: tiha ispuna i tanka ivica; pritisak samo malo posvetli. */
fun Modifier.glass(shape: Shape, pressed: Float = 0f, strength: Float = 1f): Modifier = this
    .clip(shape)
    .background(Color.White.copy(alpha = (0.055f + 0.09f * pressed) * strength), shape)
    .border(1.dp, Color.White.copy(alpha = (0.085f + 0.14f * pressed) * strength.coerceAtMost(1f)), shape)

/**
 * Povrsina mehura: meka radijalna ispuna, tanka ivica i diskretan odsjaj gore-levo
 * (racuna se po manjoj dimenziji, pa radi i za krug i za pilulu). [lit] 0..1 = pritisnut/izabran.
 */
fun Modifier.bubble(shape: Shape, lit: Float = 0f): Modifier = this
    .clip(shape)
    .background(
        Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f + 0.07f * lit), Color.White.copy(alpha = 0.035f + 0.05f * lit))),
        shape,
    )
    .border(1.dp, Color.White.copy(alpha = 0.10f + 0.16f * lit), shape)
    .drawBehind {
        // Odsjaj ostaje mali i uz gornju-levu ivicu i na velikom mehuru (D-pad).
        val r = size.minDimension / 2f
        val g = minOf(size.minDimension, 96.dp.toPx())
        val c = Offset(r * 0.6f, r * 0.5f)
        drawOval(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent), center = c, radius = g * 0.28f),
            topLeft = Offset(c.x - g * 0.24f, c.y - g * 0.16f), size = androidx.compose.ui.geometry.Size(g * 0.48f, g * 0.32f),
        )
    }

/** Zele-trzaj (~1 s): kratko spljosti pa se oprugom vrati kroz nekoliko titraja. */
suspend fun androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>.wobble(amount: Float = 0.12f) {
    snapTo(amount)
    animateTo(0f, spring(dampingRatio = 0.22f, stiffness = 260f))
}

/**
 * Taster daljinskog: na dodir odmah salje "dole" (D), kratko zavibrira i blago se utisne;
 * drzanje salje ponavljanja (R) kao pravi daljinski, pustanje salje "gore" (U).
 */
@Composable
fun RemoteKey(
    shape: Shape,
    onDown: () -> Unit,
    onUp: () -> Unit,
    modifier: Modifier = Modifier,
    onRepeat: (() -> Unit)? = null,
    strength: Float = 1f,
    /** true = mehur (ispuna/odsjaj mehura) koji se pri pustanju zatrese. */
    bubble: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val jelly = remember { androidx.compose.animation.core.Animatable(0f) }
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val down0 = androidx.compose.runtime.rememberUpdatedState(onDown)
    val up0 = androidx.compose.runtime.rememberUpdatedState(onUp)
    val rep0 = androidx.compose.runtime.rememberUpdatedState(onRepeat)
    var down by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (down) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = if (down) 2200f else 500f), label = "press")
    Box(
        modifier = modifier
            .graphicsLayer {
                val s = 1f - 0.04f * press
                val j = jelly.value
                scaleX = s * (1f + j); scaleY = s * (1f - j)
            }
            .then(if (bubble) Modifier.bubble(shape, press) else Modifier.glass(shape, press, strength))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    down = true
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    down0.value()
                    var repeater: Job? = null
                    if (rep0.value != null) repeater = scope.launch {
                        delay(420)
                        while (true) { rep0.value?.invoke(); delay(75) }
                    }
                    waitForUpOrCancellation()
                    repeater?.cancel()
                    down = false
                    if (bubble) scope.launch { jelly.wobble(0.08f) }
                    up0.value()
                }
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/** Tanka linija koja deli sekcije. */
@Composable
fun Hairline(modifier: Modifier = Modifier, vertical: Boolean = false, thickness: Dp = 1.dp) {
    Box(
        modifier.then(
            if (vertical) Modifier.drawBehind {
                drawLine(Color.White.copy(alpha = 0.14f), Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), thickness.toPx())
            } else Modifier.drawBehind {
                drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), thickness.toPx())
            },
        ),
    )
}

/** Mala svetla tacka (dekoracija sa mockup-a). */
fun Modifier.glowDot(alpha: Float = 0.9f): Modifier = drawBehind {
    val r = size.minDimension / 2
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = alpha * 0.45f), Color.Transparent), radius = r * 3f, center = center), radius = r * 3f)
    drawCircle(Color.White.copy(alpha = alpha), radius = r)
}
