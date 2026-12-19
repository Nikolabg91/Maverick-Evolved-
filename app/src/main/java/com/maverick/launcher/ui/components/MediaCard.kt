package com.maverick.launcher.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import coil.compose.AsyncImage
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.ContentType
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.i18n.Strings
import com.maverick.launcher.data.Provider
import com.maverick.launcher.ui.theme.Accents
import kotlin.random.Random

/** Banner filma/serije/videa/kanala. U donjem desnom uglu je bedz servisa na kom je ORIGINALNO izasao. */
@Composable
fun MediaCard(
    item: ContentItem,
    width: Dp,
    height: Dp,
    focusEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    val strings = LocalStrings.current
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, spring(dampingRatio = 0.8f, stiffness = 380f), label = "cardScale")
    val shape = RoundedCornerShape(if (large) 26.dp else 20.dp)
    Box(
        modifier = modifier
            .size(width, height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .focusProperties { canFocus = focusEnabled }
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .clip(shape)
            .drawBehind { drawArtwork(item) }
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = Color.White.copy(alpha = if (focused) 0.95f else 0.14f),
                shape = shape,
            ),
    ) {
        Artwork(item, Modifier.matchParentSize())
        Box(
            Modifier
                .matchParentSize()
                .background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.78f))),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = if (large) 20.dp else 14.dp, bottom = if (large) 18.dp else 12.dp, end = if (large) 110.dp else 76.dp),
        ) {
            Text(
                text = item.title,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = if (large) 22.sp else 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.remainingMinutes?.let { listOfNotNull(item.subtitle, strings.remaining(it)).joinToString(" • ") }
                    ?: item.subtitle
                    ?: listOfNotNull(itemLabel(item, strings), item.year?.toString()).joinToString(" • "),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = if (large) 13.sp else 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.progress?.let { p ->
                Box(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.22f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(p)
                            .height(3.dp)
                            .background(Accents.Media),
                    )
                }
            }
        }
        OriginBadge(
            provider = item.origin,
            small = !large,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(if (large) 16.dp else 10.dp),
        )
    }
}

/** Samo za screenshot testove: slike sa diska umesto interneta. */
val LocalPreviewArt = androidx.compose.runtime.staticCompositionLocalOf<(ContentItem) -> androidx.compose.ui.graphics.ImageBitmap?> { { null } }

/** Slika (poster/pozadina/thumbnail) preko apstraktne rezervne grafike. */
@Composable
fun Artwork(item: ContentItem, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) {
        LocalPreviewArt.current(item)?.let { androidx.compose.foundation.Image(it, null, modifier, contentScale = ContentScale.Crop) }
        return
    }
    if (item.imageUrl == null) return
    AsyncImage(
        model = item.imageUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

/** Zanr (horor, dokumentarac, akcija...) ako je poznat, inace tip (film/serija). */
fun itemLabel(item: com.maverick.launcher.data.ContentItem, strings: Strings): String =
    item.genre?.let { genreLabel(it, strings.home != "Home") } ?: typeLabel(item.type, strings)

private val GENRES_SR = mapOf(
    "action" to "Akcija", "adventure" to "Avantura", "animation" to "Animirani", "biography" to "Biografija",
    "comedy" to "Komedija", "crime" to "Krimi", "documentary" to "Dokumentarac", "drama" to "Drama",
    "family" to "Porodični", "fantasy" to "Fantastika", "history" to "Istorijski", "horror" to "Horor",
    "music" to "Muzički", "musical" to "Mjuzikl", "mystery" to "Misterija", "romance" to "Romansa",
    "sci-fi" to "Naučna fantastika", "science fiction" to "Naučna fantastika", "sport" to "Sport", "sports" to "Sport",
    "thriller" to "Triler", "war" to "Ratni", "western" to "Vestern", "reality-tv" to "Rijaliti", "talk-show" to "Tok šou",
    "game-show" to "Kviz", "news" to "Vesti", "short" to "Kratki", "film-noir" to "Noar", "anime" to "Anime",
    "family_kids" to "Porodični", "tech_science" to "Nauka", "education" to "Obrazovni", "animal_wildlife" to "Priroda",
    "arts" to "Umetnost", "entertainment" to "Zabava", "life_style" to "Životni stil", "travel" to "Putovanja",
    "gaming" to "Igre", "shopping" to "Kupovina",
)

private val GENRES_EN = mapOf(
    "family_kids" to "Family", "tech_science" to "Science", "animal_wildlife" to "Wildlife", "life_style" to "Lifestyle",
)

fun genreLabel(genre: String, serbian: Boolean): String {
    val key = genre.trim().lowercase()
    return (if (serbian) GENRES_SR[key] else GENRES_EN[key])
        ?: genre.trim().lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
}

fun typeLabel(type: ContentType, strings: Strings): String = when (type) {
    ContentType.MOVIE -> strings.movie
    ContentType.SERIES -> strings.series
    ContentType.VIDEO -> strings.video
    ContentType.CHANNEL -> strings.channel
    ContentType.MUSIC -> strings.track
}

/** Bedz servisa (tekst u bojama servisa). Ako original nije poznat, ne prikazuje se nista. */
@Composable
fun OriginBadge(provider: Provider, modifier: Modifier = Modifier, small: Boolean = false) {
    if (provider.badge.isEmpty()) return
    serviceLogo(provider)?.let { return LogoTag(it, provider.name, modifier) }
    // "Cinema" (theatrical release) follows the UI language; other badges are brand names.
    val text = if (provider.id == "cinema") com.maverick.launcher.ui.i18n.LocalStrings.current.cinema.uppercase() else provider.badge
    Text(
        text = text,
        color = Color(provider.textColor),
        fontWeight = FontWeight.Black,
        fontSize = if (small) 9.sp else 12.sp,
        letterSpacing = 0.5.sp,
        maxLines = 1,
        modifier = modifier
            .background(Color(provider.color), RoundedCornerShape(6.dp))
            .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
            .padding(horizontal = if (small) 6.dp else 8.dp, vertical = if (small) 2.dp else 3.dp),
    )
}

/** Privremena apstraktna grafika (gradijent + meki krugovi) dok ne stignu pravi posteri. */
fun DrawScope.drawArtwork(item: ContentItem) {
    val c1 = Color(item.palette.first)
    val c2 = Color(item.palette.second)
    drawRect(Brush.linearGradient(listOf(c1, c2), start = Offset.Zero, end = Offset(size.width, size.height)))
    val rnd = Random(item.id.hashCode())
    repeat(4) {
        val center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height * 0.8f)
        val radius = size.minDimension * (0.25f + rnd.nextFloat() * 0.6f)
        drawCircle(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.10f + rnd.nextFloat() * 0.12f), Color.Transparent),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )
    }
    drawCircle(
        Brush.radialGradient(listOf(c1.copy(alpha = 0.7f), Color.Transparent), center = Offset(size.width, 0f), radius = size.width * 0.6f),
        radius = size.width * 0.6f,
        center = Offset(size.width, 0f),
    )
}
