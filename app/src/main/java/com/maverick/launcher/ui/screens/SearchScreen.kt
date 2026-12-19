package com.maverick.launcher.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maverick.launcher.ui.components.topFade
import com.maverick.launcher.ui.components.LocalHeaderBackground
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.maverick.launcher.data.SearchKind
import com.maverick.launcher.data.SearchResult
import com.maverick.launcher.ui.components.GlassTabs
import com.maverick.launcher.data.YOUTUBE_SEARCH_ID
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.components.Artwork
import com.maverick.launcher.ui.components.itemLabel
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.LauncherUiState
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.components.GlassPill
import com.maverick.launcher.ui.components.LiveClock
import com.maverick.launcher.ui.components.OriginBadge
import com.maverick.launcher.ui.components.SectionHeader
import com.maverick.launcher.ui.components.drawArtwork

/** Pretraga kroz sve izvore; desno se vidi aplikacija u kojoj bi se naslov pokrenuo. */
@Composable
fun SearchScreen(state: LauncherUiState, actions: LauncherActions, focusEnabled: Boolean) {
    val strings = LocalStrings.current
    val field = remember { FocusRequester() }
    val firstResult = remember { FocusRequester() }
    val groups = remember(state.searchResults) { groupResults(state.searchResults) }
    RestoreFocus(field, focusEnabled)
    LaunchedEffect(state.searchGo) {
        if (state.searchGo == 0) return@LaunchedEffect
        // Rezultati mozda jos stizu: probaj par puta.
        repeat(20) {
            if (runCatching { firstResult.requestFocus() }.isSuccess && state.searchResults.isNotEmpty()) return@LaunchedEffect
            kotlinx.coroutines.delay(150)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SectionHeader(
            screen = Screen.SEARCH,
            center = { SearchField(state.searchQuery, actions.search, field, focusEnabled) },
            trailing = { LiveClock() },
        )
        // Sta se trazi: samo izabrana vrsta, pa su rezultati brzi i bez mesanja.
        Box(Modifier.fillMaxWidth().padding(start = 48.dp, top = 8.dp)) {
            GlassTabs(
                labels = listOf(strings.tabMovies, strings.tabSeries, strings.tabYoutube),
                selected = state.searchKind.ordinal.takeIf { state.searchKind != SearchKind.ALL } ?: -1,
                onSelect = { actions.pickSearchKind(SearchKind.entries[it]) },
                focusEnabled = focusEnabled,
                accent = com.maverick.launcher.ui.theme.Accents.Media,
                compact = true,
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().topFade(LocalHeaderBackground.current, 20.dp),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 14.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    text = when {
                        state.searchQuery.length < 2 -> strings.searchSources
                        groups.isNotEmpty() -> strings.results(groups.size)
                        // "Nema rezultata" tek kad se pretraga zavrsi.
                        state.searching -> strings.searching
                        else -> strings.noResults(state.searchQuery)
                    },
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    letterSpacing = 1.sp,
                )
            }
            itemsIndexed(groups, key = { _, g -> g.key }) { i, group ->
                SearchResultRow(group, focusEnabled, if (i == 0) Modifier.focusRequester(firstResult) else Modifier) { r -> actions.openContent(r.item, r.source) }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, requester: FocusRequester, focusEnabled: Boolean) {
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    GlassPill(
        modifier = Modifier.width(520.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(LocalStrings.current.searchHint, color = Color.White.copy(alpha = 0.45f), fontSize = 17.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = TextStyle(color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(Color.White),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                // Posle "Search" na tastaturi: sakrij tastaturu i predji na rezultate.
                // Tastatura se vraca tek kad se polje ponovo izabere.
                keyboardActions = KeyboardActions(onSearch = {
                    keyboard?.hide()
                    focusManager.moveFocus(FocusDirection.Down)
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(requester)
                    .focusProperties { canFocus = focusEnabled }
                    .onFocusChanged {
                        // Fokus napusta polje -> tastatura se sklanja.
                        if (focused && !it.isFocused) keyboard?.hide()
                        focused = it.isFocused
                    },
            )
        }
        if (focused) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(50)),
            )
        }
    }
}

/** Isti naslov sa vise servisa = jedan red; servisi su cipovi desno (prvi = OK na redu). */
internal data class ResultGroup(val key: String, val results: List<SearchResult>) {
    val item get() = results.first().item
}

/** Grupise po naslovu + godini + tipu, redosled po prvom pojavljivanju; "trazi na YouTube-u" ostaje sam. */
internal fun groupResults(results: List<SearchResult>): List<ResultGroup> =
    results.groupBy { r ->
        if (r.item.id == YOUTUBE_SEARCH_ID) "yt:${r.source.id}"
        else "${r.item.title.trim().lowercase()}|${r.item.year ?: ""}|${r.item.type}"
    }.map { (key, list) -> ResultGroup(key, list.distinctBy { it.source.id }) }

@Composable
private fun SearchResultRow(group: ResultGroup, focusEnabled: Boolean, extra: Modifier = Modifier, onOpen: (SearchResult) -> Unit) {
    val strings = LocalStrings.current
    val item = group.item
    val isYoutubeSearch = item.id == YOUTUBE_SEARCH_ID
    val multi = group.results.size > 1
    var focused by remember { mutableStateOf(false) }
    var anyFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (anyFocused) 1.02f else 1f, label = "row")
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged { anyFocused = it.hasFocus }
            .background(Color.White.copy(alpha = if (anyFocused) 0.13f else 0.05f), shape)
            .border(if (focused) 2.dp else 1.dp, Color.White.copy(alpha = if (focused) 0.8f else if (anyFocused) 0.3f else 0.12f), shape)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = extra
                .weight(1f)
                .focusProperties { canFocus = focusEnabled }
                .onFocusChanged { focused = it.isFocused }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onOpen(group.results.first()) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(width = 112.dp, height = 63.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .drawBehind { drawArtwork(item) },
                contentAlignment = Alignment.Center,
            ) {
                Artwork(item, Modifier.matchParentSize())
                if (isYoutubeSearch) Icon(Icons.Filled.Search, null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (isYoutubeSearch) strings.searchOnYoutube(item.title) else item.title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(itemLabel(item, strings), item.year?.toString(), item.subtitle?.takeIf { it.length < 30 })
                        .joinToString(" • "),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    maxLines = 1,
                )
            }
            OriginBadge(item.origin, small = true)
            Spacer(Modifier.width(28.dp))
            Box(
                Modifier
                    .width(1.dp)
                    .height(36.dp)
                    .background(Color.White.copy(alpha = 0.15f)),
            )
            if (!multi) {
                Text(
                    text = group.results.first().source.name,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.width(150.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
        }
        if (multi) {
            Spacer(Modifier.width(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                group.results.forEach { r -> SourceChip(r.source.name, focusEnabled) { onOpen(r) } }
            }
            Spacer(Modifier.width(6.dp))
        }
    }
}

/** Servis u redu pretrage (kad isti naslov ima vise servisa). */
@Composable
private fun SourceChip(name: String, focusEnabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Text(
        text = name,
        color = if (focused) Color(0xFF15161A) else Color.White,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        maxLines = 1,
        modifier = Modifier
            .focusProperties { canFocus = focusEnabled }
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .background(Color.White.copy(alpha = if (focused) 0.92f else 0.08f), shape)
            .border(1.dp, Color.White.copy(alpha = if (focused) 0.9f else 0.2f), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
