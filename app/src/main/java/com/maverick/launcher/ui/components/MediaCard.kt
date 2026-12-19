package com.maverick.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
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
import kotlin.random.Random

/** Samo za screenshot testove: slike sa diska umesto interneta. */
val LocalPreviewArt = androidx.compose.runtime.staticCompositionLocalOf<(ContentItem) -> androidx.compose.ui.graphics.ImageBitmap?> { { null } }

/** Slika (poster/pozadina/thumbnail); dok ne stigne (ili ako je nema) crta se apstraktna grafika, a posle samo slika. */
@Composable
fun Artwork(item: ContentItem, modifier: Modifier = Modifier) {
    if (LocalInspectionMode.current) {
        val art = LocalPreviewArt.current(item)
        if (art == null) Box(modifier.drawBehind { drawArtwork(item) })
        else androidx.compose.foundation.Image(art, null, modifier, contentScale = ContentScale.Crop)
        return
    }
    if (item.imageUrl == null) return Box(modifier.drawBehind { drawArtwork(item) })
    var loaded by remember(item.imageUrl) { mutableStateOf(false) }
    AsyncImage(
        model = item.imageUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        onSuccess = { loaded = true },
        modifier = modifier.drawBehind { if (!loaded) drawArtwork(item) },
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
