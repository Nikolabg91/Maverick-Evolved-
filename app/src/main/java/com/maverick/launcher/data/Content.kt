package com.maverick.launcher.data

enum class ContentType { MOVIE, SERIES, VIDEO, CHANNEL, MUSIC }

/**
 * Servis/aplikacija. Dve uloge:
 *  - origin: gde je naslov ORIGINALNO izasao (bedz u donjem desnom uglu bannera),
 *  - source: aplikacija preko koje se pusta (prikazuje se u pretrazi desno).
 */
data class Provider(
    val id: String,
    val name: String,
    val badge: String,
    val color: Long,
    val textColor: Long = 0xFFFFFFFF,
    val packageNames: List<String> = emptyList(),
)

object Providers {
    val NETFLIX = Provider("netflix", "Netflix", "NETFLIX", 0xFFE50914, packageNames = listOf("com.netflix.ninja", "com.netflix.mediaclient"))
    val PRIME = Provider("prime", "Prime Video", "prime video", 0xFF1A98FF, packageNames = listOf("com.amazon.amazonvideo.livingroom", "com.amazon.avod.thirdpartyclient"))
    val MAX = Provider("max", "HBO Max", "max", 0xFF002BE7, packageNames = listOf("com.wbd.stream", "com.hbo.hbonow"))
    val DISNEY = Provider("disney", "Disney+", "Disney+", 0xFF0E3A8C, packageNames = listOf("com.disney.disneyplus"))
    val APPLE = Provider("apple", "Apple TV", "tv", 0xFF1C1C1E, packageNames = listOf("com.apple.atve.androidtv.appletv"))
    val HULU = Provider("hulu", "Hulu", "hulu", 0xFF1CE783, textColor = 0xFF0B0B0B, packageNames = listOf("com.hulu.livingroomplus"))
    val PARAMOUNT = Provider("paramount", "Paramount+", "Paramount+", 0xFF0064FF, packageNames = listOf("com.cbs.ott"))
    val PEACOCK = Provider("peacock", "Peacock", "peacock", 0xFF000000, packageNames = listOf("com.peacocktv.peacockandroid"))
    val YOUTUBE = Provider("youtube", "YouTube", "YouTube", 0xFFFF0033, packageNames = listOf("com.google.android.youtube.tv"))
    val SMARTTUBE = Provider(
        "smarttube", "SmartTube", "SmartTube", 0xFFE53935,
        packageNames = listOf("org.smarttube.stable", "org.smarttube.beta", "com.teamsmart.videomanager.tv", "com.liskovsoft.smarttubetv.beta", "com.liskovsoft.smarttubetv"),
    )
    val STREMIO = Provider("stremio", "Stremio", "Stremio", 0xFF7B5BF5, packageNames = listOf("com.stremio.one", "com.strem.io"))
    val EON = Provider("eon", "EON (SBB)", "EON", 0xFF00A0DF, packageNames = listOf("com.ug.eon.android.tv", "com.united.eon.tv", "rs.sbb.eon.tv"))
    val IRIS = Provider("iris", "Iris TV", "Iris", 0xFF6C3BD1)
    val MOVE = Provider("move", "Move TV", "Move", 0xFFFF6A00)
    val VOYO = Provider("voyo", "VOYO", "VOYO", 0xFF6A1B9A, packageNames = listOf("voyo.rs.android"))
    val IQIYI = Provider("iqiyi", "iQIYI", "iQIYI", 0xFF00BE06, packageNames = listOf("com.iqiyi.i18n.tv"))
    val SPOTIFY = Provider("spotify", "Spotify", "Spotify", 0xFF1DB954, textColor = 0xFF0B0B0B, packageNames = listOf("com.spotify.tv.android", "com.spotify.music"))
    val DEEZER = Provider("deezer", "Deezer", "deezer", 0xFFA238FF, packageNames = listOf("deezer.android.tv", "deezer.android.app"))
    val TUNEIN = Provider("tunein", "TuneIn Radio", "TuneIn", 0xFF14D8CC, textColor = 0xFF0B0B0B, packageNames = listOf("tunein.player", "radiotime.player"))
    /** Original jos nije poznat (bedz se ne prikazuje). */
    val UNKNOWN = Provider("unknown", "", "", 0x00000000)
    /** Bioskopsko izdanje (nije original nijednog streaming servisa). */
    val CINEMA = Provider("cinema", "Bioskop", "BIOSKOP", 0xFF3A3A3A)

    val YT_MUSIC = Provider("ytmusic", "YouTube Music", "YT Music", 0xFFFF0033, packageNames = listOf("com.google.android.youtube.tvmusic", "com.google.android.apps.youtube.music"))
    val TIDAL = Provider("tidal", "TIDAL", "TIDAL", 0xFF000000, packageNames = listOf("com.aspiro.tidal"))
    val AMAZON_MUSIC = Provider("amazonmusic", "Amazon Music", "music", 0xFF25D1DA, textColor = 0xFF0B0B0B, packageNames = listOf("com.amazon.music.tv", "com.amazon.mp3"))

    val KNOWN = listOf(NETFLIX, PRIME, MAX, DISNEY, APPLE, HULU, PARAMOUNT, PEACOCK, YOUTUBE, SMARTTUBE, STREMIO, EON, IRIS, MOVE, VOYO, IQIYI, SPOTIFY, DEEZER, TUNEIN, YT_MUSIC, TIDAL, AMAZON_MUSIC)
    val MUSIC = listOf(SPOTIFY, DEEZER, TUNEIN, YT_MUSIC, TIDAL, AMAZON_MUSIC)
    /** Poznati video servisi: njihov sadrzaj nikad ne ide u Muziku. */
    val VIDEO = KNOWN - MUSIC.toSet()

    /** Poznat provider za paket, ili genericki sa imenom aplikacije. */
    fun forPackage(pkg: String, label: String? = null): Provider =
        KNOWN.firstOrNull { pkg in it.packageNames }
            ?: Provider(pkg, label ?: pkg.substringAfterLast('.'), (label ?: pkg.substringAfterLast('.')).take(14), 0xFF3A4150, packageNames = listOf(pkg))

    /** Ime servisa/mreze (Wikidata, TVmaze) -> streaming provider, ili null. */
    fun fromServiceName(name: String): Provider? {
        val n = name.lowercase()
        return when {
            "netflix" in n -> NETFLIX
            "prime video" in n || "amazon" in n -> PRIME
            "apple tv" in n || n == "apple" -> APPLE
            "disney+" in n -> DISNEY
            "hbo" in n || n == "max" -> MAX
            "hulu" in n -> HULU
            "paramount+" in n -> PARAMOUNT
            "peacock" in n -> PEACOCK
            "youtube" in n -> YOUTUBE
            else -> null
        }
    }

    /** TV mreza koja nije streaming servis (npr. AMC, BBC One) -> neutralni bedz. */
    fun network(name: String) = Provider("net-" + name.lowercase(), name, name.take(14), 0xFF3A4150)
}

data class ContentItem(
    val id: String,
    val title: String,
    val type: ContentType,
    val year: Int?,
    /** Gde je ORIGINALNO izaslo (bedz). */
    val origin: Provider,
    /** Aplikacija koja je objavila stavku / preko koje se pusta. */
    val source: Provider? = null,
    val availableOn: List<Provider> = listOfNotNull(source),
    /** Boje rezervne grafike dok se slika ne ucita (ili ako je nema). */
    val palette: Pair<Long, Long> = paletteFor(id),
    val imageUrl: String? = null,
    /** Npr. "S04E03", ime kanala, izvodjac. */
    val subtitle: String? = null,
    val progress: Float? = null,
    val remainingMinutes: Int? = null,
    val imdbId: String? = null,
    /** intent:// ili deep link za direktno pustanje. */
    val launchUri: String? = null,
    val launchPackage: String? = null,
    val isNew: Boolean = false,
    val isPopular: Boolean = false,
    /** Zanr (engleski kljuc, npr. "Horror"); prevodi se pri prikazu. */
    val genre: String? = null,
    val description: String? = null,
    val rating: String? = null,
    val runtime: String? = null,
    /** TV uzivo: kanal na kom je emisija (kljuc iz vodica) i njegov logo. */
    val channelId: String? = null,
    val logoUrl: String? = null,
)

/** [moreLike] = polica "Slicno kao: <title>" (naslov je ime snimka, prefiks se prevodi pri prikazu). */
data class Shelf(val title: String, val items: List<ContentItem>, val provider: Provider? = null, val moreLike: Boolean = false, val logos: Boolean = false)

/** Glavni meni (gore). */
enum class MediaTab { LIVE, MOVIES, SERIES, YOUTUBE }

data class MediaFeed(
    val new: List<ContentItem> = emptyList(),
    val continueWatching: List<ContentItem> = emptyList(),
    val popular: List<ContentItem> = emptyList(),
    /** Kanali aplikacija (Android TV preview kanali) u istom formatu kao filmovi. */
    val channels: List<Shelf> = emptyList(),
    val loading: Boolean = false,
)

data class MusicFeed(
    val nowPlaying: ContentItem? = null,
    val recent: List<ContentItem> = emptyList(),
    val playlists: List<ContentItem> = emptyList(),
    val genres: List<ContentItem> = emptyList(),
)

/** Sta se trazi prvo (izbor iznad rezultata). ALL = pretraga sa telefona, kao i do sada. */
enum class SearchKind { MOVIES, SERIES, TUBE, ALL }

data class SearchResult(val item: ContentItem, val source: Provider)

/** Specijalan rezultat: "Pretrazi na YouTube-u (SmartTube)". */
const val YOUTUBE_SEARCH_ID = "yt-search"

fun paletteFor(seed: String): Pair<Long, Long> {
    val h = (seed.hashCode() and 0x7fffffff) % 360
    fun hsv(hue: Int, s: Float, v: Float): Long {
        val c = v * s
        val x = c * (1 - kotlin.math.abs((hue / 60f) % 2 - 1))
        val m = v - c
        val (r, g, b) = when (hue / 60) {
            0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
        }
        fun ch(f: Float) = ((f + m) * 255).toLong().coerceIn(0, 255)
        return 0xFF000000 or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
    }
    return hsv(h, 0.6f, 0.22f) to hsv((h + 30) % 360, 0.55f, 0.75f)
}
