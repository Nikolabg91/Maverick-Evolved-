package com.maverick.remote

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sekcije launchera kao mehurici u jednom redu. TV otvara TV aplikaciju (EON na profilu iz podesavanja launchera),
 * a drzanje sekciju TV uzivo; ostali otvaraju svoju sekciju. Novi mehurici se naduvaju jedan za drugim, dodir ih zatrese.
 */
@Composable
fun SectionBubbles(s: RStrings, selected: String?, onSelect: (String?) -> Unit, send: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(100.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Bubble(SIZE, 0, selected == "live", { onSelect(null); send("O tv") }, onHold = { onSelect("live"); send("O live") }) { BubbleLabel(s.tv) }
        listOf("movies" to s.movies, "series" to s.series, "tube" to s.tube).forEachIndexed { i, (key, text) ->
            Bubble(SIZE, i + 1, selected == key, { onSelect(key); send("O $key") }) { BubbleLabel(text) }
        }
    }
}

private val SIZE = 82.dp

@Composable
private fun BubbleLabel(text: String) {
    BasicText(text, style = label(10.5f, FontWeight.SemiBold, alpha = 0.92f, spacing = 1.1f), maxLines = 1)
}

/**
 * Stakleni mehur: pri pojavi se naduva (opruga sa prebacajem, redom po [index]),
 * dodir ga zatrese kao zele (~1 s) i posalje komandu.
 */
@Composable
private fun Bubble(size: Dp, index: Int, selected: Boolean, onTap: () -> Unit, onHold: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    val view = LocalView.current
    val inspection = LocalInspectionMode.current
    val scope = rememberCoroutineScope()
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val appear = remember { Animatable(if (inspection) 1f else 0f) }
    val jelly = remember { Animatable(0f) }
    var down by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (down) 0.93f else 1f, spring(dampingRatio = 0.5f, stiffness = if (down) 2200f else 600f), label = "bubblePress")
    val sel by animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "bubbleSel")
    LaunchedEffect(Unit) {
        if (inspection) return@LaunchedEffect
        delay(index * 65L)
        appear.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 320f))
    }
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                val a = appear.value
                val j = jelly.value
                scaleX = a * press * (1f + j)
                scaleY = a * press * (1f - j)
                alpha = a.coerceIn(0f, 1f)
            }
            .bubble(CircleShape, sel)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        down = true
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        tryAwaitRelease()
                        down = false
                    },
                    onLongPress = if (onHold == null) null else { _ ->
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        scope.launch { jelly.wobble() }
                        hold?.invoke()
                    },
                    onTap = {
                        scope.launch { jelly.wobble() }
                        tap()
                    },
                )
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}
