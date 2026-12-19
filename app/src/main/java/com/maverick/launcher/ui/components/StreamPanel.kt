package com.maverick.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.ContentType
import com.maverick.launcher.data.Episode
import com.maverick.launcher.data.StreamLink
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.StreamWindow
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.theme.Accents

/**
 * Tecno staklo: providno telo kroz koje se vidi zamucena pozadina, svetla ivica koja se "lomi" (jaka gore levo,
 * slaba u sredini, odsjaj dole desno), tanak unutrasnji rub i mek odsjaj pri vrhu.
 */
fun Modifier.liquidGlass(radius: Dp): Modifier = drawBehind {
    val r = CornerRadius(radius.toPx())
    val d = density
    for (i in 1..5) drawRoundRect(Color.Black.copy(alpha = 0.07f), Offset(-i * 3f * d, -i * 2f * d + 6f * d), Size(size.width + i * 6f * d, size.height + i * 5f * d), CornerRadius(r.x + i * 3f * d))
    drawRoundRect(Color(0xFF17110C).copy(alpha = 0.58f), cornerRadius = r)
    drawRoundRect(
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.20f), 0.35f to Color.White.copy(alpha = 0.05f), 0.7f to Color.White.copy(alpha = 0.03f), 1f to Accents.Media.copy(alpha = 0.10f),
            start = Offset.Zero, end = Offset(size.width, size.height),
        ),
        cornerRadius = r,
    )
    // Mek odsjaj ispod gornje ivice.
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.13f), Color.Transparent), startY = 0f, endY = 46f * d), cornerRadius = r)
    val edge = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.85f), 0.22f to Color.White.copy(alpha = 0.28f), 0.5f to Color.White.copy(alpha = 0.10f),
        0.8f to Color.White.copy(alpha = 0.24f), 1f to Color.White.copy(alpha = 0.65f),
        start = Offset.Zero, end = Offset(size.width, size.height),
    )
    drawRoundRect(edge, cornerRadius = r, style = Stroke(1.6f * d))
    // Debljina stakla: drugi rub malo unutra, obrnutog smera svetla.
    val i = 5f * d
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.16f)), start = Offset.Zero, end = Offset(size.width, size.height)),
        Offset(i, i), Size(size.width - 2 * i, size.height - 2 * i), CornerRadius(r.x - i), style = Stroke(3f * d),
    )
}

/** Prozor preko zamucenog ekrana: (sezona i epizoda) -> dodaci u slideru -> linkovi izabranog dodatka. OK na linku pusta. */
@Composable
fun StreamPanel(window: StreamWindow, focusEnabled: Boolean, actions: LauncherActions) {
    val inspection = LocalInspectionMode.current
    if (androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current != null) BackHandler(onBack = actions.closeStreams)
    val grow = remember { Animatable(if (inspection) 1f else 0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 320f)) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(800.dp, 470.dp)
                .graphicsLayer {
                    val g = grow.value
                    scaleX = 0.86f + 0.14f * g; scaleY = 0.86f + 0.14f * g; alpha = g.coerceIn(0f, 1f)
                }
                .liquidGlass(34.dp)
                .padding(24.dp),
        ) {
            window.item?.let { Streams(window, it, focusEnabled, actions) }
        }
    }
}

@Composable
private fun Streams(w: StreamWindow, item: ContentItem, focusEnabled: Boolean, actions: LauncherActions) {
    val strings = LocalStrings.current
    val s = strings.evo
    val inspection = LocalInspectionMode.current
    val series = item.type == ContentType.SERIES
    val addonFocus = remember { FocusRequester() }
    val firstLink = remember { FocusRequester() }
    val links = w.addon?.let { w.links[it.url] }
    val addons = w.shownAddons

    // Fokus: cim se dodaci ucitaju ide na izabrani dodatak; OK na dodatku spusta na linkove.
    LaunchedEffect(addons.isNotEmpty(), focusEnabled) {
        if (focusEnabled && addons.isNotEmpty()) { withFrameNanos { }; runCatching { addonFocus.requestFocus() } }
    }
    var wantLinks by remember { mutableStateOf(false) }
    LaunchedEffect(wantLinks, links) {
        if (wantLinks && !links.isNullOrEmpty()) { withFrameNanos { }; runCatching { firstLink.requestFocus() }; wantLinks = false }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(114.dp, 64.dp).clip(RoundedCornerShape(12.dp)).drawBehind { drawArtwork(item) }) { Artwork(item, Modifier.matchParentSize()) }
            Column(Modifier.padding(start = 16.dp)) {
                Text(item.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = listOfNotNull(
                    w.episode?.let { "S${it.season}:E${it.number}  ${it.title}" },
                    item.genre?.let { genreLabel(it, strings.home != "Home") }, item.year?.toString(), item.runtime, item.rating?.let { "IMDb $it" },
                )
                Text(meta.joinToString("  •  "), Modifier.padding(top = 3.dp), color = Color.White.copy(alpha = 0.68f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (series) Episodes(w, focusEnabled, actions)

        if (w.loadingAddons) { Note("…"); return@Column }
        if (w.unreadable) {
            val open = remember { FocusRequester() }
            LaunchedEffect(focusEnabled) { if (focusEnabled) { withFrameNanos { }; runCatching { open.requestFocus() } } }
            Note(s.stremioUnreadable)
            EvoButton(s.openInStremio, Icons.Filled.PlayArrow, true, focusEnabled, Modifier.padding(top = 14.dp).focusRequester(open), first = true, onClick = actions.openInStremio)
            return@Column
        }
        if (w.addons.isEmpty()) { Note(s.noAddons); return@Column }
        if (series && !w.loadingEpisodes && w.episode == null) { Note(s.noLinks); return@Column }
        // Prazni dodaci se ne prikazuju; dok bar jedan jos trazi, na kraju reda stoje tri tacke.
        if (addons.isEmpty()) { Note(if (w.pending || w.loadingEpisodes) s.loadingLinks else s.noLinks); return@Column }
        LazyRow(
            Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 5.dp),
        ) {
            itemsIndexed(addons, key = { _, a -> a.url }) { _, addon ->
                val on = addon == w.addon
                GlassOption(
                    selected = on, focusEnabled = focusEnabled,
                    modifier = if (on) Modifier.focusRequester(addonFocus) else Modifier,
                    // Samo prelazak preko dodatka vec ucitava njegove linkove.
                    onFocused = { actions.pickAddon(addon) },
                    onClick = { actions.pickAddon(addon); wantLinks = true },
                ) {
                    if (addon.logo != null && !inspection) AsyncImage(addon.logo, null, contentScale = ContentScale.Fit, modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)))
                    else Icon(Icons.Filled.Extension, null, tint = if (on) Accents.Media else Color.White.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
                    Text(addon.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
                }
            }
            if (w.pending) item(key = "pending") { Text("…", Modifier.padding(start = 6.dp, top = 8.dp), color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp) }
        }
        when {
            links.isNullOrEmpty() -> Unit
            else -> {
                Text(s.links(links.size), Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = androidx.compose.runtime.key(w.addon) { rememberLazyListState() },
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(start = 4.dp, end = 4.dp, top = 5.dp, bottom = 8.dp),
                ) {
                    itemsIndexed(links) { i, link ->
                        LinkRow(
                            link, focusEnabled, previewFocus = i == 0,
                            modifier = if (i == 0) Modifier.focusRequester(firstLink).focusProperties { up = addonFocus } else Modifier,
                        ) { actions.playLink(link) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Note(text: String) = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text(text, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
}

/** Sezone kao cipovi u istom redu sa epizodama: jedan red, levo-desno. */
@Composable
private fun Episodes(w: StreamWindow, focusEnabled: Boolean, actions: LauncherActions) {
    val s = LocalStrings.current.evo
    if (w.episodes.isEmpty()) { if (w.loadingEpisodes) Text("…", Modifier.padding(top = 12.dp), color = Color.White); return }
    val seasons = remember(w.episodes) { w.episodes.map { it.season }.distinct() }
    val shown = remember(w.episodes, w.season) { w.episodes.filter { it.season == w.season } }
    if (seasons.size > 1) LazyRow(
        Modifier.padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 3.dp),
        state = rememberLazyListState(seasons.indexOf(w.season).coerceAtLeast(0)),
    ) {
        itemsIndexed(seasons, key = { _, n -> n }) { _, n ->
            GlassOption(n == w.season, focusEnabled, compact = true, onClick = { actions.pickSeason(n) }) {
                Text("${s.season} $n", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
    val list = rememberLazyListState(shown.indexOf(w.episode).coerceAtLeast(0))
    LaunchedEffect(w.season) { list.scrollToItem(shown.indexOf(w.episode).coerceAtLeast(0)) }
    LazyRow(
        Modifier.padding(top = 4.dp), state = list,
        horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
    ) {
        itemsIndexed(shown, key = { _, e -> e.id }) { _, e -> EpisodeOption(e, e == w.episode, focusEnabled) { actions.pickEpisode(e) } }
    }
}

@Composable
private fun EpisodeOption(e: Episode, selected: Boolean, focusEnabled: Boolean, onClick: () -> Unit) {
    GlassOption(selected, focusEnabled, modifier = Modifier.width(170.dp), compact = true, radius = 12.dp, onClick = onClick) {
        Text("${e.number}", color = if (selected) Accents.Media else Color.White.copy(alpha = 0.6f), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(e.title, Modifier.padding(start = 9.dp), color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Stavka od stakla (dodatak, sezona, epizoda): izabrana je topla, u fokusu svetli. */
@Composable
private fun GlassOption(
    selected: Boolean,
    focusEnabled: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    radius: Dp = 22.dp,
    onFocused: () -> Unit = {},
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val amount by animateFloatAsState(if (focused) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 450f), label = "option")
    val shape = RoundedCornerShape(radius)
    Row(
        modifier
            .graphicsLayer { val k = 1f + 0.04f * amount; scaleX = k; scaleY = k }
            .focusProperties { canFocus = focusEnabled }
            .onFocusChanged { if (it.isFocused && !focused) onFocused(); focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .amberFocus({ amount }, radius)
            .background(if (selected) Accents.Media.copy(alpha = 0.20f + 0.1f * amount) else Color.White.copy(alpha = 0.07f + 0.1f * amount), shape)
            .border(if (focused) 2.dp else 1.dp, if (focused || selected) Accents.Media.copy(alpha = if (focused) 1f else 0.6f) else Color.White.copy(alpha = 0.16f), shape)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun LinkRow(link: StreamLink, focusEnabled: Boolean, modifier: Modifier = Modifier, previewFocus: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val on = focused || (previewFocus && LocalInspectionMode.current)
    val amount by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.9f, stiffness = 500f), label = "link")
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .focusProperties { canFocus = focusEnabled }
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .amberFocus({ amount }, 14.dp)
            .background(Color.White.copy(alpha = 0.05f + 0.11f * amount), shape)
            .border(if (on) 2.dp else 1.dp, if (on) Accents.Media else Color.White.copy(alpha = 0.09f), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(54.dp)) {
            Text(
                link.quality ?: "–", color = if (link.quality == "4K") Color(0xFF1B120A) else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(if (link.quality == "4K") Accents.Media else Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Text(link.title, Modifier.weight(1f).padding(start = 6.dp, end = 12.dp), color = Color.White.copy(alpha = if (on) 1f else 0.86f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        link.seeds?.let {
            Icon(Icons.Filled.People, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.size(15.dp))
            Text(it, Modifier.padding(start = 5.dp, end = 14.dp), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
        }
        link.size?.let { Text(it, Modifier.width(66.dp), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1) }
        Icon(Icons.Filled.PlayArrow, null, tint = if (on) Accents.Media else Color.White.copy(alpha = 0.35f), modifier = Modifier.size(20.dp))
    }
}
