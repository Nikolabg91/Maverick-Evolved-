package com.maverick.remote

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.People
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

/**
 * Izbor linka za film ili epizodu: isti prozor koji je otvoren na TV-u ([Streams]).
 * Serija: sezona → epizoda; zatim dodatak (Torrentio...) i link. Dodir na link ga pusta na TV-u.
 */
@Composable
fun LinksScreen(lang: String, w: Streams, send: (String) -> Unit, onPlay: () -> Unit, onClose: () -> Unit) {
    val s = RStrings.of(lang)
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().height(76.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteKey(CircleShape, onDown = {}, onUp = onClose, modifier = Modifier.size(50.dp)) {
                Glyph(Icons.AutoMirrored.Rounded.ArrowBack, 22.dp, 0.9f)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                BasicText(w.title, style = label(18f, FontWeight.SemiBold, alpha = 1f, spacing = 0.1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (w.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    BasicText(w.subtitle, style = label(12.5f, FontWeight.Normal, alpha = 0.6f, spacing = 0.1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (w.image != null) {
                Spacer(Modifier.width(12.dp))
                AsyncImage(w.image, null, contentScale = ContentScale.Crop, modifier = Modifier.size(44.dp, 64.dp).clip(RoundedCornerShape(8.dp)))
            }
        }
        if (w.series && w.seasons.size > 1) Chips(w.seasons.map { "$it" to s.season(it) }, "${w.season}") { send("LS $it") }
        if (w.series && w.episodes.isNotEmpty()) Chips(w.episodes.map { it.id to "${it.number}. ${it.title}" }, w.episode) { send("LE $it") }
        if (w.addons.isNotEmpty()) Chips(w.addons.map { "${it.key}" to it.name }, "${w.addon}") { send("LA $it") }
        Spacer(Modifier.height(6.dp))
        val note = when {
            w.error == "unreadable" -> s.stremioUnreadable
            w.error == "noaddons" -> s.noAddons
            w.links.isNotEmpty() -> null
            w.busy -> s.loadingLinks
            else -> s.noLinks
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (note != null) BasicText(
                note, style = label(14f, alpha = 0.6f, spacing = 0.2f).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 34.dp, start = 24.dp, end = 24.dp),
            )
            // Novi dodatak ili epizoda: lista krece od vrha.
            key(w.addon, w.episode) {
                LazyColumn(
                    state = rememberLazyListState(), contentPadding = PaddingValues(top = 10.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize().edgeFade(),
                ) {
                    itemsIndexed(w.links) { i, l -> LinkRow(l) { send("LP ${w.addon} $i"); onPlay() } }
                }
            }
        }
    }
}

/** Red dugmica koji se prevlaci levo-desno; izabrani je svetliji i uvek na ekranu. */
@Composable
private fun Chips(items: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    val view = LocalView.current
    val state = rememberLazyListState()
    val at = items.indexOfFirst { it.first == selected }
    LaunchedEffect(at, items.size) { if (at > 0) state.animateScrollToItem(at) }
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        itemsIndexed(items, key = { _, it -> it.first }) { _, (id, text) ->
            val on = id == selected
            val pick by rememberUpdatedState { onPick(id) }
            Box(
                Modifier
                    .height(42.dp)
                    .glass(RoundedCornerShape(50), if (on) 1f else 0f, strength = if (on) 1.1f else 0.85f)
                    .pointerInput(id) { detectTapGestures { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); pick() } }
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 230.dp),
                    style = label(13f, if (on) FontWeight.SemiBold else FontWeight.Medium, alpha = if (on) 1f else 0.6f, spacing = 0.2f),
                )
            }
        }
    }
}

@Composable
private fun LinkRow(l: StreamLink, onClick: () -> Unit) {
    val view = LocalView.current
    var pressed by remember { mutableStateOf(false) }
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = if (pressed) 2500f else 500f), label = "link")
    val click by rememberUpdatedState(onClick)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.05f + 0.09f * press))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { pressed = true; tryAwaitRelease(); pressed = false },
                    onTap = { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); click() },
                )
            }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(54.dp)) {
            val best = l.quality == "4K"
            BasicText(
                l.quality.ifBlank { "–" }, maxLines = 1,
                style = label(11.5f, FontWeight.Bold, alpha = 0.95f, spacing = 0f).let { if (best) it.copy(color = Color(0xFF111214)) else it },
                modifier = Modifier.background(Color.White.copy(alpha = if (best) 0.92f else 0.13f), RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            BasicText(l.title, style = label(13.5f, FontWeight.Medium, alpha = 0.95f, spacing = 0f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (l.size.isNotBlank() || l.seeds.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val meta = label(12f, FontWeight.Normal, alpha = 0.6f, spacing = 0.1f)
                    if (l.size.isNotBlank()) { BasicText(l.size, style = meta, maxLines = 1); Spacer(Modifier.width(14.dp)) }
                    // Koliko ljudi deli torent: vise = brze krece.
                    if (l.seeds.isNotBlank()) { Glyph(Icons.Rounded.People, 15.dp, 0.6f); Spacer(Modifier.width(5.dp)); BasicText(l.seeds, style = meta, maxLines = 1) }
                }
            }
        }
    }
}
