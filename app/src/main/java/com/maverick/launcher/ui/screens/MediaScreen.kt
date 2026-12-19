@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.maverick.launcher.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.ContentType
import com.maverick.launcher.data.MediaTab
import com.maverick.launcher.data.Shelf
import com.maverick.launcher.data.StreamingService
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.LauncherUiState
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.Artwork
import com.maverick.launcher.ui.components.EvoCard
import com.maverick.launcher.ui.components.EvoTopBar
import com.maverick.launcher.ui.components.GlassBubble
import com.maverick.launcher.ui.components.GlassTabs
import com.maverick.launcher.ui.components.LocalHeaderBackground
import com.maverick.launcher.ui.components.OriginBadge
import com.maverick.launcher.ui.components.Progress
import com.maverick.launcher.ui.components.drawArtwork
import com.maverick.launcher.ui.components.genreLabel
import com.maverick.launcher.ui.components.topFade
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.i18n.Strings
import com.maverick.launcher.ui.theme.Accents

private val EDGE = 48.dp
private val CARD = 205.dp
private val CHANNEL_CARD = 150.dp

/**
 * Pocetni ekran: TV uzivo / Filmovi / Serije / Tube. Gore meni (i podmeni servisa za filmove i serije),
 * zatim istaknut naslov koji prati karticu u fokusu, dole police. OK na kartici pusta sadrzaj.
 */
@Composable
fun MediaScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val strings = LocalStrings.current
    val evo = strings.evo
    val tab = state.mediaTab
    val feed = state.mediaFeed
    val firstCard = remember { FocusRequester() }
    val tabsFocus = remember { FocusRequester() }
    val serviceFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val withServices = tab == MediaTab.MOVIES || tab == MediaTab.SERIES
    val shelves = shelvesFor(state, strings)

    // Povratak iz pretrage / podesavanja: fokus ostaje na tom dugmetu (samo prvi put).
    val settingsFocus = remember { FocusRequester() }
    var cameFrom by remember { mutableStateOf(FocusMemory[Screen.MEDIA.name].also { FocusMemory[Screen.MEDIA.name] = null }) }
    LaunchedEffect(Unit) { repeat(3) { withFrameNanos { } }; cameFrom = null }
    // Kartica na kojoj je bio fokus pre docka / prozora: tu se i vraca.
    var lastCard by remember(tab, state.service) { mutableStateOf<String?>(null) }
    val lastFocus = remember { FocusRequester() }
    val restore = when {
        cameFrom == "search" -> searchFocus
        cameFrom == "settings" -> settingsFocus
        shelves.isEmpty() -> tabsFocus
        shelves.withIndex().any { (i, s) -> s.items.any { "$i/${it.id}" == lastCard } } -> lastFocus
        else -> firstCard
    }
    // Promena taba ne otima fokus iz menija; sadrzaj ga dobija samo na pocetku i posle docka / prozora.
    var tabHasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(focusEnabled, shelves.isNotEmpty()) {
        if (!focusEnabled || tabHasFocus) return@LaunchedEffect
        withFrameNanos { }
        runCatching { restore.requestFocus() }
    }

    // Istaknuti naslov kasni malo za fokusom, da brzo listanje ne ucitava svaku veliku sliku.
    val all = shelves.flatMap { it.items }
    var focusedId by remember(tab, state.service) { mutableStateOf<String?>(null) }
    var heroId by remember(tab, state.service) { mutableStateOf<String?>(null) }
    LaunchedEffect(focusedId) { if (focusedId != null) { kotlinx.coroutines.delay(220); heroId = focusedId } }
    val hero = all.firstOrNull { it.id == heroId } ?: all.firstOrNull()

    LaunchedEffect(hero?.id) { hero?.let(actions.loadDetails) }

    Box(Modifier.fillMaxSize()) {
        HeroArt(hero)
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(10.dp))
            EvoTopBar(
                state.weather, state.network, state.bluetooth, state.battery, state.activeProfile?.name,
                beforeClock = {
                    TopButton(Icons.Filled.Settings, strings.settings, 78, focusEnabled, Modifier.focusRequester(settingsFocus)) {
                        FocusMemory[Screen.MEDIA.name] = "settings"
                        actions.openScreen(Screen.SETTINGS)
                    }
                },
            ) {
                GlassTabs(
                    labels = listOf(evo.tabLive, strings.tabMovies, strings.tabSeries, strings.tabYoutube),
                    selected = tab.ordinal,
                    onSelect = { actions.selectMediaTab(MediaTab.entries[it]) },
                    focusEnabled = focusEnabled,
                    selectedRequester = tabsFocus,
                    accent = Accents.Media,
                    modifier = Modifier.trackFocus { tabHasFocus = it },
                )
                Spacer(Modifier.width(8.dp))
                SearchButton(focusEnabled, Modifier.focusRequester(searchFocus)) {
                    FocusMemory[Screen.MEDIA.name] = "search"
                    actions.openScreen(Screen.SEARCH)
                }
            }
            if (withServices) Box(Modifier.fillMaxWidth().padding(top = 2.dp), contentAlignment = Alignment.Center) {
                val services = StreamingService.entries
                GlassTabs(
                    labels = listOf(evo.all) + services.map { it.provider.name },
                    selected = state.service?.let { it.ordinal + 1 } ?: 0,
                    onSelect = { actions.selectService(if (it == 0) null else services[it - 1]) },
                    focusEnabled = focusEnabled,
                    selectedRequester = serviceFocus,
                    accent = Accents.Media,
                    compact = true,
                    logos = listOf(null) + services.map { com.maverick.launcher.ui.components.serviceLogo(it.provider) },
                    modifier = Modifier.focusProperties { up = tabsFocus }.trackFocus { tabHasFocus = it },
                )
            }
            if (shelves.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(bottom = 60.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            feed.loading -> "…"
                            tab == MediaTab.LIVE -> evo.liveEmpty
                            tab == MediaTab.YOUTUBE -> strings.emptyYoutube
                            state.service != null -> evo.serviceEmpty
                            else -> strings.emptyFeed
                        },
                        color = Color.White.copy(alpha = 0.65f), fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.width(560.dp),
                    )
                }
                return@Column
            }
            val topMenu = if (withServices) serviceFocus else tabsFocus
            HeroPanel(
                item = hero, state = state,
                modifier = Modifier.padding(start = EDGE, top = if (withServices) 8.dp else 16.dp).height(if (withServices) 206.dp else 212.dp),
            )
            Spacer(Modifier.height(8.dp))
            val density = LocalDensity.current
            // Red u fokusu uvek staje na vrh liste (naslov police ostaje vidljiv).
            val pin = remember(density) {
                object : BringIntoViewSpec {
                    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) = offset - with(density) { 36.dp.toPx() }
                }
            }
            val rowSpec = LocalBringIntoViewSpec.current
            CompositionLocalProvider(LocalBringIntoViewSpec provides pin) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().topFade(LocalHeaderBackground.current, 6.dp),
                    contentPadding = PaddingValues(bottom = 70.dp),
                ) {
                    itemsIndexed(shelves, key = { i, s -> "$i-${s.title}" }) { i, shelf ->
                        CompositionLocalProvider(LocalBringIntoViewSpec provides rowSpec) {
                            ShelfRow(
                                shelf, focusEnabled, actions,
                                firstFocus = if (i == 0) firstCard else null,
                                lastId = lastCard?.takeIf { it.substringBefore('/') == "$i" }?.substringAfter('/'), lastFocus = lastFocus,
                                up = if (i == 0) topMenu else null,
                                highlightFirst = i == 0,
                                // Isti naslov moze biti na vise polica: pamti se i polica.
                                onFocused = { lastCard = "$i/${it.id}"; focusedId = it.id },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.trackFocus(onChange: (Boolean) -> Unit) = onFocusChanged { onChange(it.hasFocus) }

private fun shelvesFor(state: LauncherUiState, s: Strings): List<Shelf> = buildList {
    val feed = state.mediaFeed
    when (state.mediaTab) {
        MediaTab.LIVE -> feed.channels.forEach { add(it.copy(title = s.evo.liveShelf(it.title))) }
        else -> {
            val mine = state.myList.filter { it.type == if (state.mediaTab == MediaTab.SERIES) ContentType.SERIES else ContentType.MOVIE }
                .takeIf { state.mediaTab != MediaTab.YOUTUBE && state.service == null }.orEmpty()
            if (feed.continueWatching.isNotEmpty()) add(Shelf(s.shelfContinue, feed.continueWatching))
            if (mine.isNotEmpty()) add(Shelf(s.evo.myList, mine))
            val popular = Shelf(if (state.mediaTab == MediaTab.YOUTUBE) s.shelfRecommended else s.shelfPopular, feed.popular)
            val new = Shelf(s.shelfNew, feed.new)
            (if (state.service != null) listOf(popular, new) else listOf(new, popular)).forEach { if (it.items.isNotEmpty()) add(it) }
            feed.channels.forEach {
                add(
                    when {
                        it.moreLike -> it.copy(title = "${s.moreLike}: ${it.title}")
                        // Police servisa su zanrovi (engleski kljuc); kanali aplikacija imaju svoje nazive.
                        state.service != null && it.provider == null -> it.copy(title = genreLabel(it.title, s.home != "Home"))
                        else -> it
                    },
                )
            }
        }
    }
}.map { it.copy(items = it.items.distinctBy(ContentItem::id)) }

/** Velika slika istaknutog naslova, prelivena u pozadinu levo i dole. */
@Composable
private fun HeroArt(item: ContentItem?) {
    if (item == null) return
    Crossfade(item, animationSpec = tween(450), label = "hero", modifier = Modifier.fillMaxWidth().height(400.dp)) { shown ->
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.horizontalGradient(0.16f to Color.Black.copy(alpha = 0.10f), 0.62f to Color.Black, startX = 0f, endX = size.width), blendMode = BlendMode.DstIn)
                    drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.26f), 0.17f to Color.Black.copy(alpha = 0.38f), 0.34f to Color.Black.copy(alpha = 0.95f), 0.6f to Color.Black.copy(alpha = 0.9f), 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
        ) {
            Box(Modifier.fillMaxSize().drawWithContent { drawArtwork(shown) })
            Artwork(shown, Modifier.fillMaxSize())
        }
    }
}

/** Ostrvo sa informacijama o naslovu u fokusu. Nema dugmadi: OK na kartici pusta, dugi OK dodaje na listu. */
@Composable
private fun HeroPanel(item: ContentItem?, state: LauncherUiState, modifier: Modifier = Modifier) {
    if (item == null) return
    val s = LocalStrings.current
    val live = item.channelId != null
    val title = item.type == ContentType.MOVIE || item.type == ContentType.SERIES
    val info = item.imdbId?.let { state.details[it] }
    val video = if (item.type == ContentType.VIDEO) remember(item.id) { com.maverick.launcher.data.YoutubeSource.videoId(item) }?.let { state.videos[it] } else null
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .width(470.dp)
            .background(Brush.linearGradient(listOf(Color(0xB32A2018), Color(0x99140F0A))), shape)
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.06f))), shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val badge = item.origin.takeIf { it.badge.isNotEmpty() } ?: item.source
            if (badge != null) OriginBadge(badge, small = true)
            if (live) Text(
                item.subtitle.orEmpty(), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                modifier = Modifier.padding(start = if (badge != null && badge.badge.isNotEmpty()) 10.dp else 0.dp),
            )
        }
        val clip = item.type == ContentType.VIDEO
        Text(item.title, Modifier.padding(top = 6.dp), color = Color.White, fontSize = if (clip) 18.sp else 23.sp, lineHeight = if (clip) 22.sp else 27.sp, fontWeight = FontWeight.Bold, maxLines = if (clip) 2 else 1, overflow = TextOverflow.Ellipsis)
        if (item.type == ContentType.VIDEO) {
            VideoInfo(item, video, s, Modifier.weight(1f))
            item.progress?.let { Progress(it, Modifier.padding(top = 6.dp)) }
            return@Column
        }
        val local = s.home != "Home"
        val genres = info?.genres?.take(3)?.joinToString(", ") { genreLabel(it, local) }?.ifBlank { null } ?: item.genre?.let { genreLabel(it, local) }
        val meta = listOfNotNull(
            (item.year ?: info?.year)?.toString(),
            genres,
            item.subtitle.takeIf { !live },
            item.runtime ?: info?.runtime,
            (item.rating ?: info?.rating)?.let { "IMDb $it" },
            info?.country?.substringBefore(","),
            item.remainingMinutes?.let(s.remaining),
        )
        if (meta.isNotEmpty()) Text(meta.joinToString("  •  "), Modifier.padding(top = 3.dp), color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        (item.description ?: info?.description)?.let {
            Text(it, Modifier.padding(top = 6.dp), color = Color.White.copy(alpha = 0.84f), fontSize = 12.sp, lineHeight = 16.sp, maxLines = if (live) 5 else if (info != null) 2 else 3, overflow = TextOverflow.Ellipsis)
        }
        info?.director?.takeIf { it.isNotEmpty() }?.let { InfoLine(s.evo.director, it.take(2).joinToString(", ")) }
        info?.cast?.takeIf { it.isNotEmpty() }?.let { InfoLine(s.evo.cast, it.take(4).joinToString(", ")) }
        Spacer(Modifier.weight(1f))
        item.progress?.let { Progress(it, Modifier.padding(top = 6.dp)) }
        if (live || title) {
            val on = if (live) item.channelId in state.favoriteChannels else state.myList.any { it.id == item.id }
            Text(s.evo.holdOk(on), Modifier.padding(top = 6.dp), color = if (on) Accents.Media else Color.White.copy(alpha = 0.45f), fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
        }
    }
}

/** YouTube snimak: kanal i pratioci, pregledi, datum, trajanje, lajkovi, pa opis koliko stane. */
@Composable
private fun VideoInfo(item: ContentItem, v: com.maverick.launcher.data.YoutubeSource.Video?, s: com.maverick.launcher.ui.i18n.Strings, modifier: Modifier) = Column(modifier) {
    val small = Modifier.padding(top = 4.dp)
    (v?.channel ?: item.subtitle)?.let { name ->
        Row(small, verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f, fill = false), color = Color.White, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            v?.subscribers?.let { Text("  •  $it", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1) }
        }
    }
    val facts = listOfNotNull(v?.views, v?.likes?.let(s.evo.likes), v?.duration ?: item.runtime)
    if (facts.isNotEmpty()) Text(facts.joinToString("  •  "), small, color = Color.White.copy(alpha = 0.86f), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    val time = listOfNotNull(v?.date, v?.ago?.takeIf { it != v.date }, item.remainingMinutes?.let(s.remaining))
    if (time.isNotEmpty()) Text(time.joinToString("  •  "), Modifier.padding(top = 2.dp), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    (v?.description ?: item.description)?.let {
        Text(it, Modifier.padding(top = 6.dp).weight(1f, fill = false), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, lineHeight = 16.sp, maxLines = 5, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun InfoLine(label: String, value: String) = Row(Modifier.padding(top = 4.dp)) {
    Text("$label:  ", color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, lineHeight = 15.sp)
    Text(value, color = Color.White.copy(alpha = 0.9f), fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun SearchButton(focusEnabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) =
    TopButton(Icons.Filled.Search, LocalStrings.current.search, 77, focusEnabled, modifier, onClick)

@Composable
private fun TopButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, seed: Int, focusEnabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    GlassBubble(
        onClick = onClick,
        tint = Accents.Neutral,
        seed = seed,
        focusEnabled = focusEnabled,
        focusedScale = 1.12f,
        modifier = modifier.size(44.dp),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ShelfRow(
    shelf: Shelf,
    focusEnabled: Boolean,
    actions: LauncherActions,
    firstFocus: FocusRequester?,
    lastId: String?,
    lastFocus: FocusRequester,
    up: FocusRequester?,
    highlightFirst: Boolean,
    onFocused: (ContentItem) -> Unit,
) {
    Column {
        Row(Modifier.padding(start = EDGE, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(shelf.title, color = Color.White.copy(alpha = 0.92f), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            shelf.provider?.let {
                Spacer(Modifier.width(10.dp))
                OriginBadge(it, small = true)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(start = EDGE, end = 40.dp, top = 9.dp, bottom = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            itemsIndexed(shelf.items, key = { _, it -> it.id }) { i, item ->
                EvoCard(
                    item = item,
                    width = if (shelf.logos) CHANNEL_CARD else CARD,
                    channel = shelf.logos,
                    first = i == 0,
                    focusEnabled = focusEnabled,
                    previewFocus = i == 0 && highlightFirst && focusEnabled,
                    onFocused = { onFocused(item) },
                    onClick = { actions.openContent(item, null) },
                    onLongClick = { actions.toggleList(item) }.takeIf { item.channelId != null || item.type == ContentType.MOVIE || item.type == ContentType.SERIES },
                    modifier = Modifier
                        .then(if (i == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier)
                        .then(if (item.id == lastId) Modifier.focusRequester(lastFocus) else Modifier)
                        .then(if (up != null) Modifier.focusProperties { this.up = up } else Modifier),
                )
            }
        }
    }
}
