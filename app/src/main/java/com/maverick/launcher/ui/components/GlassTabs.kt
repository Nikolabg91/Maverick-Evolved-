@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.maverick.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import kotlinx.coroutines.launch

private const val TAB_WOBBLE_SECONDS = 0.6f
private const val TAB_WOBBLE_AMPLITUDE = 0.07f

/**
 * Staklena pilula sa tabovima. Oznaka izabranog taba klizi kao kap: prednja ivica
 * krene brze od zadnje (malo se razvuce) i diskretno zatalasa, pa se smiri.
 * Fokus samo oznacava tab (svetlija pozadina); sekcija se menja tek pritiskom OK.
 */
@Composable
fun GlassTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    focusEnabled: Boolean,
    modifier: Modifier = Modifier,
    /** Fokus koji se zakaci na izabrani tab (npr. "gore" sa prvog reda sadrzaja). */
    selectedRequester: FocusRequester? = null,
    /** Boja oznake izabranog taba (null = neutralno staklo). */
    accent: Color? = null,
    /** Manja pilula (podmeni servisa). */
    compact: Boolean = false,
    /** Logo umesto teksta za tab na istom mestu (null = tekst). */
    logos: List<ServiceLogo?> = emptyList(),
) {
    var focusedTab by remember { mutableStateOf(-1) }
    val starts = remember(labels.size) { mutableStateListOf(*Array(labels.size) { -1f }) }
    val ends = remember(labels.size) { mutableStateListOf(*Array(labels.size) { -1f }) }
    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val left = remember { Animatable(-1f) }
    val right = remember { Animatable(-1f) }
    val wobbleTime = remember { mutableFloatStateOf(0f) }
    val wobbleAmp = remember { mutableFloatStateOf(0f) }
    val geometry = remember { BlobGeometry(seed = 5, irregularity = 0f) }
    val outline = remember { OutlineBuilder(220) }
    var rowFocused by remember { mutableStateOf(false) }

    val targetStart = starts.getOrNull(selected) ?: -1f
    val targetEnd = ends.getOrNull(selected) ?: -1f
    LaunchedEffect(selected, targetStart, targetEnd) {
        if (targetStart < 0f) return@LaunchedEffect
        if (left.value < 0f) {
            left.snapTo(targetStart)
            right.snapTo(targetEnd)
            return@LaunchedEffect
        }
        val movingRight = targetStart > left.value
        launch { left.animateTo(targetStart, spring(dampingRatio = 0.62f, stiffness = if (movingRight) 220f else 650f)) }
        launch { right.animateTo(targetEnd, spring(dampingRatio = 0.62f, stiffness = if (movingRight) 650f else 220f)) }
        launch {
            val start = withFrameNanos { it }
            while (true) {
                val t = (withFrameNanos { it } - start) / 1_000_000_000f
                if (t >= TAB_WOBBLE_SECONDS) break
                val decay = 1f - t / TAB_WOBBLE_SECONDS
                wobbleTime.floatValue = t
                wobbleAmp.floatValue = TAB_WOBBLE_AMPLITUDE * decay * decay
            }
            wobbleAmp.floatValue = 0f
        }
    }

    Row(
        modifier = modifier
            .onGloballyPositioned { rowCoords = it }
            .onFocusChanged { rowFocused = it.hasFocus }
            .drawBehind {
                val bg = outline.stadium(center.x, center.y, size.width / 2f, size.height / 2f)
                drawGlass(bg, center.x, center.y, size.width / 2f, size.height / 2f, Color.White, 0f, baseFill = Color.Black.copy(alpha = 0.28f))
                // Pre prve animacije (i u preview-u) crtaj direktno na izabranom tabu.
                val l = if (left.value >= 0f) left.value else starts.getOrElse(selected) { -1f }
                val r = if (right.value >= 0f) right.value else ends.getOrElse(selected) { -1f }
                if (l >= 0f && r > l) {
                    val inset = 5.dp.toPx()
                    val halfH = size.height / 2f - inset
                    val halfW = ((r - l) / 2f).coerceAtLeast(halfH)
                    val cx = (l + r) / 2f
                    val t = wobbleTime.floatValue
                    val a = wobbleAmp.floatValue
                    val path = outline.stadium(cx, center.y, halfW, halfH) { th -> geometry.offset(th, t, a) }
                    val mark = accent ?: Color.White
                    drawPath(path, mark.copy(alpha = if (rowFocused) 0.36f else if (accent != null) 0.26f else 0.14f))
                    drawPath(path, mark.copy(alpha = if (rowFocused) 0.85f else 0.4f), style = Stroke(1.2f * density))
                }
            }
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 3.dp else 5.dp),
    ) {
        labels.forEachIndexed { i, label ->
            Box(
                modifier = Modifier
                    .onGloballyPositioned { c ->
                        val row = rowCoords ?: return@onGloballyPositioned
                        val x = c.positionInRoot().x - row.positionInRoot().x
                        starts[i] = x
                        ends[i] = x + c.size.width
                    }
                    .then(if (i == selected && selectedRequester != null) Modifier.focusRequester(selectedRequester) else Modifier)
                    .focusProperties {
                        canFocus = focusEnabled
                        // Levo sa prvog taba ne skace na sadrzaj ispod: tu se otvara dock.
                        if (i == 0) this.left = FocusRequester.Cancel
                    }
                    .onFocusChanged { if (it.isFocused) focusedTab = i else if (focusedTab == i) focusedTab = -1 }
                    .background(
                        if (focusedTab == i && i != selected) Color.White.copy(alpha = 0.12f) else Color.Transparent,
                        androidx.compose.foundation.shape.RoundedCornerShape(50),
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(i) }
                    .then(if (compact) Modifier.height(27.dp) else Modifier)
                    .padding(horizontal = if (compact) 13.dp else 18.dp, vertical = if (compact) 0.dp else 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                val logo = logos.getOrNull(i)
                if (logo != null) LogoImage(logo, label, alpha = if (i == selected || focusedTab == i) 1f else 0.72f)
                else Text(
                    text = label,
                    color = Color.White.copy(alpha = if (i == selected || focusedTab == i) 1f else 0.6f),
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = if (compact) 12.sp else 14.sp,
                    letterSpacing = 0.2.sp,
                )
            }
        }
    }
}
