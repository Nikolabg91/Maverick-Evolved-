@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.maverick.launcher.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.Provider
import com.maverick.launcher.ui.theme.LocalAccent
import com.maverick.launcher.ui.i18n.LocalStrings

/** Kartica ili dugme u fokusu: topla ivica + mek sjaj oko nje (slojevi poteza, bez blur-a). */
@Composable
fun Modifier.amberFocus(amount: () -> Float, radius: Dp): Modifier {
    val color = LocalAccent.current
    return drawBehind {
        val a = amount()
        if (a <= 0.01f) return@drawBehind
        for (i in 1..4) {
            val w = (2.5f + i * 3f).dp.toPx()
            drawRoundRect(color.copy(alpha = 0.10f * a), cornerRadius = CornerRadius(radius.toPx()), style = Stroke(w))
        }
    }
}

/**
 * Kartica sadrzaja: slika 16:9, oznaka izvora gore levo, naslov i napredak dole.
 * [channel] = kartica kanala: logo u sredini, ispod emisija koja je u toku.
 */
@Composable
fun EvoCard(
    item: ContentItem,
    width: Dp,
    focusEnabled: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    channel: Boolean = false,
    first: Boolean = false,
    previewFocus: Boolean = false,
    /** Dugo OK: dodaj u listu / omiljene. */
    onLongClick: (() -> Unit)? = null,
) {
    val strings = LocalStrings.current
    var focused by remember { mutableStateOf(false) }
    val on = focused || (previewFocus && LocalInspectionMode.current)
    val amount by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.85f, stiffness = 420f), label = "evoCard")
    val shape = RoundedCornerShape(14.dp)
    // Emisija bez slike: umesto prazne kartice logo kanala.
    val logoCard = channel || (item.channelId != null && item.imageUrl == null)
    Box(
        modifier
            .size(width, width * 9f / 16f)
            .graphicsLayer { val s = 1f + 0.05f * amount; scaleX = s; scaleY = s }
            .focusProperties {
                canFocus = focusEnabled
                if (first) left = FocusRequester.Cancel
            }
            .onFocusChanged { if (it.isFocused && !focused) onFocused(); focused = it.isFocused }
            .longPressOk(onLongClick, onClick)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .amberFocus({ amount }, 14.dp)
            .clip(shape)
            .then(if (logoCard) Modifier.background(Color(0xFF1D1610)) else Modifier)
            .border(if (on) 2.dp else 1.dp, if (on) LocalAccent.current else Color.White.copy(alpha = 0.13f), shape),
    ) {
        if (logoCard) ChannelContent(item) else {
            Artwork(item, Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.42f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f))))
            val live = item.channelId != null
            // Uzivo: naziv kanala; inace servis / aplikacija iz koje sadrzaj dolazi.
            if (live) Tag(item.subtitle?.substringBefore(" • ").orEmpty(), Color(0xCC15110C), Color.White, Modifier.padding(9.dp))
            else cardProvider(item)?.let { val logo = serviceLogo(it); if (logo != null) LogoTag(logo, it.name, Modifier.padding(9.dp)) else Tag(if (it.id == "cinema") strings.cinema else it.name, Color(it.color).copy(alpha = 0.92f), Color(it.textColor), Modifier.padding(9.dp)) }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.title, Modifier.weight(1f), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val end = when {
                        live -> item.subtitle?.substringAfter(" • ", "")?.let { if (item.progress != null) it.substringAfter("–") else it.substringBefore("–") }
                        item.subtitle?.contains(EPISODE) == true -> item.subtitle
                        item.progress != null -> "${(item.progress * 100).toInt()}%"
                        else -> item.year?.toString()
                    }
                    if (!end.isNullOrBlank()) Text(end, Modifier.padding(start = 8.dp), color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1)
                }
                item.progress?.let { Progress(it, Modifier.padding(top = 5.dp)) }
            }
        }
    }
}

private val EPISODE = Regex("S\\d+", RegexOption.IGNORE_CASE)

/** Izvor na kartici: servis originala ako je poznat, inace aplikacija. */
private fun cardProvider(item: ContentItem): Provider? =
    item.origin.takeIf { it.badge.isNotEmpty() } ?: item.source?.takeIf { it.badge.isNotEmpty() }

@Composable
private fun Tag(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    if (text.isEmpty()) return
    Text(
        text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = modifier.background(bg, RoundedCornerShape(6.dp)).border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

@Composable
fun Progress(value: Float, modifier: Modifier = Modifier) {
    val color = LocalAccent.current
    Box(
        modifier.fillMaxWidth().height(3.dp).drawBehind {
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(Color.White.copy(alpha = 0.22f), cornerRadius = r)
            drawRoundRect(color, Offset.Zero, Size(size.width * value.coerceIn(0f, 1f), size.height), r)
        },
    )
}

/** Logo kanala preko gornjeg dela kartice (plocice 2:1 iz APK-a vec imaju svoju podlogu), ispod emisija. */
@Composable
private fun ChannelContent(item: ContentItem) {
    val name = item.subtitle?.substringBefore(" • ").orEmpty()
    Column {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            ChannelLogo(item, name, Modifier.matchParentSize())
        }
        item.progress?.let { Progress(it) }
        Text(
            item.title, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ChannelLogo(item: ContentItem, name: String, modifier: Modifier) {
    val preview = if (LocalInspectionMode.current) LocalPreviewLogo.current(item) else null
    when {
        preview != null -> androidx.compose.foundation.Image(preview, name, modifier, contentScale = ContentScale.Crop)
        item.logoUrl == null || LocalInspectionMode.current ->
            Text(name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(horizontal = 8.dp))
        else -> AsyncImage(item.logoUrl, name, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

/** Samo za screenshot testove. */
val LocalPreviewLogo = androidx.compose.runtime.staticCompositionLocalOf<(ContentItem) -> androidx.compose.ui.graphics.ImageBitmap?> { { null } }

/** Dugo drzanje OK na daljinskom (merimo sami, kao u docku); kratko radi [onClick]. */
private fun Modifier.longPressOk(onLong: (() -> Unit)?, onClick: () -> Unit): Modifier = if (onLong == null) this else composed {
    var fired by remember { mutableStateOf(false) }
    // Otpustanje bez pritiska na istoj kartici (npr. OK koji je upravo zatvorio prozor) ne racuna se.
    var pressed by remember { mutableStateOf(false) }
    onPreviewKeyEvent { e ->
        if (e.key != Key.DirectionCenter && e.key != Key.Enter && e.key != Key.NumPadEnter) return@onPreviewKeyEvent false
        val n = e.nativeKeyEvent
        if (e.type == KeyEventType.KeyDown) {
            if (n.repeatCount == 0) { fired = false; pressed = true } else if (pressed && !fired && n.eventTime - n.downTime >= 550) { fired = true; onLong() }
        } else if (e.type == KeyEventType.KeyUp) {
            if (pressed && !fired) onClick()
            fired = false; pressed = false
        }
        true
    }
}

/** Dugme na istaknutom panelu; [primary] = puna topla boja (Gledaj). */
@Composable
fun EvoButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    focusEnabled: Boolean,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val amount by animateFloatAsState(if (focused) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 420f), label = "evoButton")
    val shape = RoundedCornerShape(50)
    val fg = if (primary) Color(0xFF1B120A) else Color.White
    Row(
        modifier
            .graphicsLayer { val s = 1f + 0.06f * amount; scaleX = s; scaleY = s }
            .focusProperties { canFocus = focusEnabled; if (first) left = FocusRequester.Cancel }
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .amberFocus({ amount }, 20.dp)
            .background(if (primary) LocalAccent.current else Color.White.copy(alpha = 0.10f + 0.12f * amount), shape)
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Color.White.copy(alpha = if (primary) 0f else 0.2f), shape)
            .padding(start = 13.dp, end = 17.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.tv.material3.Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(label, Modifier.padding(start = 6.dp), color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
