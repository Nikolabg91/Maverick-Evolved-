package com.maverick.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import kotlinx.coroutines.launch
import kotlin.math.max
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import com.maverick.launcher.data.DockSize
import kotlin.math.min

data class DockEntry(
    val key: String,
    val label: String,
    val tint: Color,
    val icon: ImageVector? = null,
    val bitmap: ImageBitmap? = null,
    /** Dugo drzanje OK: meni aplikacije (info, pomeranje, ikonica). */
    val onLongClick: (() -> Unit)? = null,
    val onClick: () -> Unit,
)

private val DOCK_MAX_HEIGHT = 508.dp
private const val DOCK_WOBBLE_SECONDS = 1.3f
private const val DOCK_WOBBLE_AMPLITUDE = 0.14f

/**
 * Dock uz levu ivicu ekrana (uspravan). Pri otvaranju se "naduva" kao balon: krene od malog kruga,
 * elasticno se razvuce u pilulu (sa prebacajem) i ivica mu se smiri posle talasanja.
 */
@Composable
fun Dock(
    visible: Boolean,
    navEntries: List<DockEntry>,
    appEntries: List<DockEntry>,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
    /** Otvoren na zahtev -> preuzmi fokus. Uvek otvoren -> ne diraj fokus. */
    grabFocus: Boolean = true,
    dockSize: DockSize = DockSize.MEDIUM,
    /** false dok je otvoren meni aplikacije (stavke trake ne primaju fokus). */
    interactive: Boolean = true,
    /** D-pad desno zatvara traku. */
    onClose: (() -> Unit)? = null,
    /** Posle zatvaranja menija fokus se vraca na ovu stavku. */
    focusKey: String? = null,
    /** Aplikacija koja se upravo premesta (▲ ▼ pomeraju, OK/Nazad zavrsava). */
    reorderKey: String? = null,
    onReorderMove: (Int) -> Unit = {},
    onReorderDone: () -> Unit = {},
) {
    val inspection = LocalInspectionMode.current
    val preview = LocalAnimPreview.current.takeIf { inspection }
    // Tema Neon: svoja traka (siljati krajevi, neonski uglovi), brzo otvaranje iz centra, bez vrtloga.
    val neon = LocalSurfaceStyle.current == com.maverick.launcher.data.HomeLayout.NEON
    val inflate = remember { Animatable(if (inspection && visible) 1f else 0f) }
    val progress = { preview ?: inflate.value }
    val wobbleTime = remember { mutableFloatStateOf(0f) }
    val wobbleAmp = remember { mutableFloatStateOf(0f) }
    var rendered by remember { mutableStateOf(inspection && visible) }
    var focusedLabel by remember { mutableStateOf(if (inspection) (appEntries + navEntries).firstOrNull()?.label.orEmpty() else "") }
    var focusedKey by remember { mutableStateOf((appEntries + navEntries).firstOrNull()?.key) }
    val geometry = remember { BlobGeometry(seed = 7, irregularity = 0f) }
    val outline = remember { OutlineBuilder(120) }
    val allEntries = appEntries + navEntries
    // Stabilni po kljucu (preziveli promenu redosleda).
    val requesterMap = remember { HashMap<String, FocusRequester>() }
    val requesters = allEntries.associate { it.key to requesterMap.getOrPut(it.key) { FocusRequester() } }
    val firstItem = allEntries.firstOrNull()?.let { requesters[it.key] } ?: remember { FocusRequester() }
    val organic = LocalSurfaceStyle.current == com.maverick.launcher.data.HomeLayout.BUBBLES
    // Sa mnogo stavki mehurici se smanje da ceo dock stane na ekran (najmanje 42dp, posle toga se lista pomera).
    val count = (navEntries.size + appEntries.size).coerceAtLeast(1)
    val bubble = minOf(dockSize.bubble.dp, (DOCK_MAX_HEIGHT / (count * 1.22f + 0.7f))).coerceAtLeast(42.dp)

    LaunchedEffect(visible, animated) {
        if (visible && inflate.value >= 1f && rendered) return@LaunchedEffect
        if (!animated) {
            rendered = visible
            inflate.snapTo(if (visible) 1f else 0f)
            return@LaunchedEffect
        }
        if (visible) {
            rendered = true
            inflate.snapTo(0f)
            if (neon) {
                inflate.animateTo(1f, tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                return@LaunchedEffect
            }
            launch {
                val start = withFrameNanos { it }
                while (true) {
                    val t = (withFrameNanos { it } - start) / 1_000_000_000f
                    if (t >= DOCK_WOBBLE_SECONDS) break
                    val decay = 1f - t / DOCK_WOBBLE_SECONDS
                    wobbleTime.floatValue = t
                    wobbleAmp.floatValue = if (organic) DOCK_WOBBLE_AMPLITUDE * decay * decay else 0f
                }
                wobbleAmp.floatValue = 0f
            }
            inflate.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 140f))
        } else if (rendered) {
            inflate.animateTo(0f, tween(if (neon) 150 else 200, easing = FastOutLinearInEasing))
            rendered = false
        }
    }
    if (!rendered) return

    LaunchedEffect(visible) {
        if (visible && grabFocus) {
            withFrameNanos { }
            runCatching { firstItem.requestFocus() }
        }
    }
    LaunchedEffect(reorderKey, appEntries.map { it.key }) {
        if (visible && reorderKey != null) {
            withFrameNanos { }
            runCatching { requesters[reorderKey]?.requestFocus() }
        }
    }
    LaunchedEffect(focusKey, interactive) {
        if (visible && interactive && focusKey != null) {
            withFrameNanos { }
            runCatching { requesters[focusKey]?.requestFocus() }
        }
    }

    val shape = remember { NeonPaths() }
    var centerY by remember { mutableFloatStateOf(0f) }
    var boxTop by remember { mutableFloatStateOf(0f) }
    val gap = bubble * 0.22f
    val scroll = androidx.compose.foundation.rememberScrollState()
    val shownAlpha = { ((progress() - 0.55f) / 0.45f).coerceIn(0f, 1f) }
    Row(modifier = modifier, verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .onGloballyPositioned { boxTop = it.positionInRoot().y }
                .drawBehind {
                    val p = progress()
                    if (p <= 0.001f) return@drawBehind
                    if (neon) {
                        // Neon: uglasta ploca koja se otvara iz sredine.
                        val h = size.height * p.coerceIn(0f, 1f)
                        translate(top = (size.height - h) / 2f) {
                            drawNeonPanel(shape, size.copy(height = h), 18.dp.toPx(), 0.7f, left = Neon.Cyan, strokeWidth = 2.dp.toPx())
                        }
                        return@drawBehind
                    }
                    // Balon: prvo se naduva u sirinu (malo preko mere), pa se razvuce u visinu.
                    val wp = (min(p * 1.6f, 1f) * (1f - 0.7f * (p - 1f))).coerceIn(0f, 1.25f)
                    val halfW = size.width / 2f * wp
                    val halfH = max(halfW, size.height / 2f * p)
                    val t = wobbleTime.floatValue
                    val a = wobbleAmp.floatValue
                    // Ista pilula kao ranije, uspravljena: crta se vodoravno pa zarotira.
                    rotate(90f) {
                        val path = outline.stadium(center.x, center.y, halfH, halfW) { th -> geometry.offset(th, t, a) }
                        drawGlass(path, center.x, center.y, halfH, halfW, Color.White, 0f, baseFill = Color(0xFF16100A).copy(alpha = 0.78f))
                    }
                }
                .padding(horizontal = bubble * 0.2f),
        ) {
            Column(
                modifier = Modifier
                    // Duga lista aplikacija se pomera za fokusom.
                    .heightIn(max = DOCK_MAX_HEIGHT)
                    .graphicsLayer { alpha = shownAlpha() }
                    .onPreviewKeyEvent { e ->
                        if (reorderKey != null) {
                            if (e.type == KeyEventType.KeyDown) when (e.key) {
                                Key.DirectionUp -> onReorderMove(-1)
                                Key.DirectionDown -> onReorderMove(1)
                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> onReorderDone()
                                else -> Unit
                            }
                            return@onPreviewKeyEvent e.key != Key.Back && e.key != Key.Escape
                        }
                        if (onClose != null && visible && e.type == KeyEventType.KeyDown && e.key == Key.DirectionRight) {
                            onClose()
                            true
                        } else false
                    }
                    .verticalScroll(scroll)
                    .padding(vertical = bubble * 0.33f),
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                @Composable
                fun item(entry: DockEntry, seed: Int, highlight: Boolean, moving: Boolean) {
                    Box(contentAlignment = Alignment.Center) {
                        DockItem(
                            entry = entry,
                            seed = seed,
                            enabled = visible && (interactive || moving),
                            bubble = bubble,
                            modifier = Modifier
                                .onGloballyPositioned { if (focusedKey == entry.key) centerY = it.positionInRoot().y + it.size.height / 2f }
                                .focusRequester(requesters.getValue(entry.key)),
                            neon = neon,
                            previewHighlight = highlight,
                            onFocused = { focusedLabel = entry.label; focusedKey = entry.key },
                        )
                        if (moving) {
                            Icon(Icons.Filled.KeyboardArrowUp, null, tint = Color.White, modifier = Modifier.align(Alignment.TopCenter).offset(y = -bubble * 0.3f).size(bubble * 0.36f))
                            Icon(Icons.Filled.KeyboardArrowDown, null, tint = Color.White, modifier = Modifier.align(Alignment.BottomCenter).offset(y = bubble * 0.3f).size(bubble * 0.36f))
                        }
                    }
                }
                appEntries.forEachIndexed { i, entry ->
                    key(entry.key) { item(entry, 200 + entry.key.hashCode() % 50, (i == 0 && grabFocus) || entry.key == reorderKey, entry.key == reorderKey) }
                }
                if (appEntries.isNotEmpty() && navEntries.isNotEmpty()) {
                    Box(Modifier.height(1.dp).width(bubble * 0.6f).background(Color.White.copy(alpha = 0.2f)))
                }
                navEntries.forEachIndexed { i, entry -> key(entry.key) { item(entry, 100 + i * 7, i == 0 && appEntries.isEmpty() && grabFocus, false) } }
            }
        }
        // Naziv pored stavke u fokusu.
        if (focusedLabel.isNotEmpty() && (visible || inspection)) Text(
            text = focusedLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
            color = Color.White,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 150.dp)
                .offset { androidx.compose.ui.unit.IntOffset(0, (centerY - boxTop - 16.dp.toPx()).toInt()) }
                .graphicsLayer { alpha = shownAlpha() }
                .padding(start = 14.dp)
                .background(Color(0xE616100A), CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                .padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun DockItem(
    entry: DockEntry,
    seed: Int,
    enabled: Boolean,
    onFocused: () -> Unit,
    bubble: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    previewHighlight: Boolean = false,
    neon: Boolean = false,
) {
    val neonColor = Neon.forKey(entry.key)
    val neonIcon = if (neon && entry.icon != null) Neon.Icons.forKey(entry.key) else null
    GlassBubble(
        onClick = entry.onClick,
        tint = entry.tint,
        seed = seed,
        focusEnabled = enabled,
        focusedScale = if (neon) 1.1f else 1.18f,
        neonRing = neon,
        neonColor = neonColor,
        onFocused = onFocused,
        previewHighlight = previewHighlight,
        onLongClick = entry.onLongClick,
        wobble = 0.45f,
        modifier = modifier.size(bubble),
    ) {
        when {
            neonIcon != null -> NeonIcon(neonIcon, neonColor, bubble * 0.5f)
            // Ikonica zadrzava svoje proporcije (Fit) i dovoljno mesta unutar mehura.
            entry.bitmap != null -> {
                // Siroki logo (baner) koristi skoro celu sirinu mehura, kvadratna ikonica ~64% – uvek u svojim proporcijama.
                val ratio = entry.bitmap.width.toFloat() / entry.bitmap.height.coerceAtLeast(1)
                val w = if (ratio > 1.3f) bubble * 0.84f else bubble * 0.64f
                Image(
                    bitmap = entry.bitmap,
                    contentDescription = entry.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(w)
                        .height(if (ratio > 1.3f) w / ratio else w)
                        .clip(RoundedCornerShape(bubble * 0.1f)),
                )
            }
            entry.icon != null -> Icon(
                imageVector = entry.icon,
                contentDescription = entry.label,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(bubble * 0.46f),
            )
        }
    }
}

/** Tanka staklena crtica uz levu ivicu: tu je dock (levo sa prve stavke, Home ili MENU ga otvaraju). Ne prima fokus. */
@Composable
fun DockHandle(modifier: Modifier = Modifier) {
    val color = if (LocalSurfaceStyle.current == com.maverick.launcher.data.HomeLayout.NEON) Neon.Cyan else Color.White
    Box(modifier.size(4.dp, 64.dp).background(color.copy(alpha = 0.32f), CircleShape))
}
