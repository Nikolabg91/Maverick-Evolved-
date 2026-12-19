package com.maverick.launcher.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.Providers
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.LauncherUiState
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.Artwork
import com.maverick.launcher.ui.components.GlassBubble
import com.maverick.launcher.ui.components.LiveClock
import com.maverick.launcher.ui.components.OriginBadge
import com.maverick.launcher.ui.components.SectionHeader
import com.maverick.launcher.ui.components.drawArtwork
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.theme.Accents

/**
 * MUZIKA (po mockup-u): levo istorija / nedavno slusano, desno omiljene playliste (veliki mehuri)
 * i najnovije po zanrovima (manji mehuri). Svaki mehur ima bedz aplikacije iz koje dolazi.
 */
@Composable
fun MusicScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val strings = LocalStrings.current
    val feed = state.musicFeed
    val first = remember { FocusRequester() }
    val empty = feed.nowPlaying == null && feed.playlists.isEmpty() && feed.genres.isEmpty()
    RestoreFocus(first, focusEnabled, empty)
    val playlistsFocus = remember { FocusRequester() }
    val genresFocus = remember { FocusRequester() }
    val noRecent = feed.nowPlaying == null && feed.recent.isEmpty()
    // Telefon (daljinski) bira sekciju: posle RestoreFocus-a prebaci fokus na nju.
    LaunchedEffect(state.musicJump) {
        val target = when (state.musicJump?.first) {
            "recent" -> first
            "playlists" -> if (noRecent) first else playlistsFocus
            "genres" -> genresFocus
            else -> return@LaunchedEffect
        }
        kotlinx.coroutines.delay(200)
        runCatching { target.requestFocus() }
    }
    val open: (ContentItem) -> Unit = { actions.openContent(it, null) }

    Column(Modifier.fillMaxSize()) {
        SectionHeader(
            screen = Screen.MUSIC,
            trailing = {
                LiveClock()
            },
        )
        if (empty) {
            EmptyMusic(state, actions, focusEnabled, first)
            return@Column
        }
        Row(
            Modifier
                .fillMaxSize()
                .padding(start = 36.dp, top = 14.dp),
        ) {
            // Levo: istorija. Ide skoro do dna (rucica trake je na sredini, ne smeta); scroll ima unutrasnji
            // razmak da ivice i sjaj mehurica (i wobble) ne budu odseceni.
            Column(
                Modifier.width(316.dp).fillMaxHeight().padding(bottom = 18.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 8.dp, end = 8.dp, bottom = 14.dp),
            ) {
                Label(strings.recentlyPlayed)
                feed.nowPlaying?.let { np ->
                    MusicBubble(
                        item = np, width = 296.dp, height = 112.dp, seed = 5, focusEnabled = focusEnabled,
                        modifier = Modifier.focusRequester(first), onClick = { open(np) }, wide = true,
                    )
                }
                Spacer(Modifier.height(10.dp))
                feed.recent.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEachIndexed { i, item ->
                            MusicBubble(
                                item = item, width = 142.dp, height = 86.dp, seed = item.id.hashCode() + i, focusEnabled = focusEnabled,
                                onClick = { open(item) }, compact = true,
                                modifier = if (feed.nowPlaying == null && i == 0 && item == feed.recent.first()) Modifier.focusRequester(first) else Modifier,
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            // Desno: playliste + zanrovi
            Column(Modifier.weight(1f).padding(bottom = 96.dp)) {
                if (feed.playlists.isNotEmpty()) {
                    Label(strings.favoritePlaylists)
                    BubbleRow(feed.playlists, 172.dp, focusEnabled, open, if (noRecent) first else playlistsFocus)
                }
                if (feed.genres.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Label(strings.newByGenre)
                    BubbleRow(feed.genres, 120.dp, focusEnabled, open, genresFocus)
                }
            }
        }
    }
}

@Composable
private fun BubbleRow(
    items: List<ContentItem>,
    size: Dp,
    focusEnabled: Boolean,
    onClick: (ContentItem) -> Unit,
    firstFocus: FocusRequester?,
) {
    LazyRow(
        contentPadding = PaddingValues(start = 4.dp, end = 44.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        itemsIndexed(items, key = { _, it -> it.id }) { i, item ->
            MusicBubble(
                item = item, width = size, height = size, seed = item.id.hashCode(), focusEnabled = focusEnabled,
                onClick = { onClick(item) },
                modifier = if (i == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
            )
        }
    }
}

/** Stakleni mehur sa omotom (krug/pilula), naslovom i bedzom izvora (Spotify, Deezer, radio...). */
@Composable
private fun MusicBubble(
    item: ContentItem,
    width: Dp,
    height: Dp,
    seed: Int,
    focusEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    wide: Boolean = false,
    compact: Boolean = false,
) {
    val tint = Color(item.palette.second)
    GlassBubble(
        onClick = onClick,
        tint = tint,
        seed = seed,
        focusEnabled = focusEnabled,
        modifier = modifier.size(width, height),
    ) {
        when {
            wide -> Row(
                // Omot je manji i dalje od ivice, da ni uvecan (fokus) ne prelazi obod mehura.
                Modifier.fillMaxSize().padding(start = 34.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(item, Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Title(item.title.uppercase(), 15.sp, TextAlign.Start)
                    Sub(item.subtitle, TextAlign.Start)
                    item.progress?.let { p ->
                        Box(
                            Modifier.padding(top = 8.dp).fillMaxWidth().height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .drawBehind {
                                    drawRect(Color.White.copy(alpha = 0.22f))
                                    drawRect(Accents.Music, size = size.copy(width = size.width * p))
                                },
                        )
                    }
                    OriginBadgeSmall(item, Modifier.padding(top = 7.dp))
                }
                Spacer(Modifier.width(18.dp))
            }
            compact -> Row(
                Modifier.fillMaxSize().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(item, Modifier.size(46.dp).clip(CircleShape))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(item.subtitle ?: item.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    OriginBadgeSmall(item, Modifier.padding(top = 4.dp))
                }
            }
            else -> {
                Cover(item, Modifier.fillMaxSize(0.82f).clip(CircleShape).alpha(0.55f).align(Alignment.Center))
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Title(item.title.uppercase(), if (height > 140.dp) 17.sp else 12.sp, TextAlign.Center)
                    if (height > 140.dp) Sub(item.subtitle, TextAlign.Center)
                    // Bedz izvora uvek unutar mehura, ispod naslova.
                    OriginBadgeSmall(item, Modifier.padding(top = if (height > 140.dp) 8.dp else 4.dp))
                }
                if (height > 140.dp) {
                    Icon(
                        Icons.Filled.PlayArrow, null, tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.align(Alignment.TopEnd).padding(top = 22.dp, end = 22.dp).size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Cover(item: ContentItem, modifier: Modifier) {
    Box(modifier.drawBehind { drawArtwork(item) }) { Artwork(item, Modifier.matchParentSize()) }
}

@Composable
private fun OriginBadgeSmall(item: ContentItem, modifier: Modifier) = OriginBadge(item.origin, modifier, small = true)


@Composable
private fun Title(text: String, size: androidx.compose.ui.unit.TextUnit, align: TextAlign) {
    Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = size, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = align, lineHeight = size * 1.1f)
}

@Composable
private fun Sub(text: String?, align: TextAlign) {
    if (text == null) return
    Text(text, color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = align)
}

@Composable
private fun Label(text: String) {
    Text(
        text = text.uppercase(),
        color = Color.White.copy(alpha = 0.6f),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}


@Composable
private fun EmptyMusic(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean, first: FocusRequester) {
    val strings = LocalStrings.current
    val musicPackages = Providers.MUSIC.flatMap { it.packageNames }.toSet()
    val apps = state.apps.filter { it.packageName in musicPackages || it.isAudio }
    Column(
        Modifier.fillMaxSize().padding(bottom = 90.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(strings.emptyMusic, color = Color.White.copy(alpha = 0.65f), fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.width(560.dp))
        if (apps.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                apps.take(6).forEachIndexed { i, app ->
                    GlassBubble(
                        onClick = { actions.launchApp(app) },
                        tint = Accents.Music,
                        seed = i * 7 + 3,
                        focusEnabled = focusEnabled,
                        modifier = Modifier.size(130.dp).then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                    ) {
                        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(app.icon, null, Modifier.size(48.dp).clip(CircleShape))
                            Spacer(Modifier.height(6.dp))
                            Text(app.label, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
