package com.maverick.launcher

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.ContentType
import com.maverick.launcher.data.Episode
import com.maverick.launcher.data.GuideChannel
import com.maverick.launcher.data.GuideProgram
import com.maverick.launcher.data.MediaFeed
import com.maverick.launcher.data.Provider
import com.maverick.launcher.data.Providers
import com.maverick.launcher.data.Shelf
import com.maverick.launcher.data.StreamAddon
import com.maverick.launcher.data.StreamLink
import com.maverick.launcher.data.TvGuide
import com.maverick.launcher.data.liveFeed
import com.maverick.launcher.ui.StreamWindow

/** Izmisljen sadrzaj za slike novih ekrana (naslovi, kanali i linkovi ne postoje). Slike: tools/gen_preview_art.py. */
object EvoDemo {
    private val cache = HashMap<String, ImageBitmap?>()

    fun art(item: ContentItem): ImageBitmap? {
        val name = item.imageUrl?.takeIf { it.startsWith("art:") }?.removePrefix("art:") ?: return null
        return cache.getOrPut(name) { javaClass.getResourceAsStream("/art/$name.jpg")?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }
    }

    private const val NOW = 1_766_170_200_000L // 19.12.2025. 19:50 (Beograd)
    private fun min(m: Int) = m * 60_000L

    fun live(): MediaFeed {
        val rows = listOf(
            listOf("k1", "Kanal 1", "Večernji dnevnik", "Vesti", "dnevnik", -20, 25, "Najvažnije vesti dana iz zemlje i sveta, vremenska prognoza i sport."),
            listOf("k2", "Sport 1", "Derbi večeri: Severni – Južni", "Fudbal", "derbi", -35, 70, "Direktan prenos."),
            listOf("k3", "Film 24", "Poslednji signal", "Triler", "signal", -50, 40, "Operater radio-stanice hvata poruku poslatu pre trideset godina."),
            listOf("k4", "Planeta", "Divljina na kraju sveta", "Dokumentarni", "divljina", -10, 45, "Godina dana u pustinji bez kapi kiše."),
            listOf("k5", "Gradska TV", "Kviz veka", "Kviz", "kviz", -15, 30, "Četiri takmičara, jedan dobitnik."),
            listOf("k6", "Sport 2", "Tenis: finale turnira", "Tenis", "tenis", -70, 50, "Direktan prenos."),
            listOf("k7", "Kuhinja TV", "Ručak za deset minuta", "Magazin", "kuhinja", -5, 25, "Brza jela od pet sastojaka."),
            listOf("k8", "Muzika+", "Noćni koncert", "Muzika", "muzika", -25, 60, "Uživo iz studija."),
        )
        val ch = rows.map { GuideChannel(it[0] as String, it[1] as String, null) }
        val p = rows.flatMap { r ->
            listOf(
                GuideProgram(r[0] as String, NOW + min(r[5] as Int), NOW + min(r[6] as Int), r[2] as String, r[3] as String, "art:" + r[4], r[7] as String),
                GuideProgram(r[0] as String, NOW + min(r[6] as Int), NOW + min(r[6] as Int + 60), "Noćni program", null, "art:nocna", null),
            )
        }
        return liveFeed(TvGuide(ch, p), NOW, Providers.EON, listOf("k2", "k4"), setOf("k1", "k2", "k3", "k4", "k5", "k6", "k7", "k8"))
    }

    private fun title(
        art: String, title: String, genre: String, year: Int, origin: Provider = Providers.UNKNOWN, type: ContentType = ContentType.MOVIE,
        progress: Float? = null, sub: String? = null, desc: String? = null, rating: String = "7.9", runtime: String = "2h 4m",
    ) = ContentItem(
        id = art + title, title = title, type = type, year = year, origin = origin, source = if (type == ContentType.VIDEO) Providers.SMARTTUBE else Providers.STREMIO,
        imageUrl = "art:$art", genre = genre, progress = progress, subtitle = sub, description = desc, rating = rating.takeIf { type != ContentType.VIDEO },
        runtime = runtime.takeIf { type != ContentType.VIDEO }, imdbId = "tt0",
    )

    private val HORIZON = title(
        "horizont", "Zvezdani horizont", "Sci-Fi", 2026, rating = "8.4", runtime = "2h 18m",
        desc = "Ekspedicija u nepoznati sektor galaksije otkriva drevni signal koji menja sudbinu čovečanstva.",
    )

    fun movies() = MediaFeed(
        continueWatching = listOf(
            title("dina", "Dina: Proročanstvo", "Sci-Fi", 2025, progress = 0.67f, rating = "8.1", desc = "Naslednik pustinjskog carstva bira između mira i proročanstva koje ga proganja."),
            title("pad", "Pad", "Thriller", 2024, progress = 0.40f), title("koreni", "Koreni", "Drama", 2023, progress = 0.80f), title("obala", "Druga obala", "Romance", 2024, progress = 0.15f),
        ),
        new = listOf(HORIZON, title("mars", "Mars 2045", "Adventure", 2026, Providers.APPLE), title("inspektor", "Inspektor", "Crime", 2026, Providers.PRIME), title("tisina", "Tišina", "Drama", 2026, Providers.NETFLIX), title("mreza", "Mreža", "Action", 2026, Providers.HULU)),
        popular = listOf(title("severna", "Severna zvezda", "Drama", 2025), title("zora", "Pred zoru", "Romance", 2024), title("nocna", "Noćna smena", "Crime", 2025), title("vrh", "Vrh", "Adventure", 2025)),
    )

    fun service(p: Provider) = MediaFeed(
        popular = listOf(
            title("tisina", "Tišina", "Drama", 2026, p, rating = "7.6", runtime = "1h 52m", desc = "Na ostrvu bez signala svetioničar pronalazi dnevnik svog prethodnika."),
            title("nocna", "Noćna smena", "Crime", 2025, p), title("mreza", "Mreža", "Action", 2026, p), title("vrh", "Vrh", "Adventure", 2025, p), title("zora", "Pred zoru", "Romance", 2024, p),
        ),
        new = listOf(title("signal", "Poslednji signal", "Thriller", 2026, p), title("severna", "Severna zvezda", "Drama", 2025, p), title("divljina", "Divljina", "Adventure", 2025, p), title("mars", "Crvena prašina", "Sci-Fi", 2026, p)),
    )

    private val INSPECTOR = title("inspektor", "Inspektor", "Crime", 2025, Providers.PRIME, ContentType.SERIES, 0.55f, "S01E04", "Iskusna inspektorka vraća se u grad koji je napustila i otvara nerešen slučaj iz detinjstva.", "8.7", "54 min")

    fun series() = MediaFeed(
        continueWatching = listOf(INSPECTOR, title("severna", "Sever", "Drama", 2024, Providers.NETFLIX, ContentType.SERIES, 0.3f, "S02E07"), title("kozmos", "Orbita", "Sci-Fi", 2025, Providers.APPLE, ContentType.SERIES, 0.8f, "S01E02"), title("zora", "Komšije", "Comedy", 2023, Providers.HULU, ContentType.SERIES, 0.2f, "S03E01")),
        new = listOf(title("mreza", "Neonske ulice", "Action", 2026, Providers.NETFLIX, ContentType.SERIES), title("pad", "Hodnik", "Horror", 2026, Providers.PARAMOUNT, ContentType.SERIES), title("divljina", "Karavan", "Adventure", 2025, Providers.PRIME, ContentType.SERIES), title("obala", "Luka", "Drama", 2025, Providers.DISNEY, ContentType.SERIES)),
    )

    private fun video(art: String, t: String, ch: String, progress: Float? = null) =
        title(art, t, "Education", 2025, Providers.YOUTUBE, ContentType.VIDEO, progress, ch).copy(id = "yt:$art", genre = null, year = null)

    fun tube() = MediaFeed(
        continueWatching = listOf(video("kozmos", "Kozmos: rađanje zvezda", "Svemir danas", 0.15f), video("vrh", "Planine iz vazduha", "Pogled drona", 0.62f), video("kuhinja", "Savršen hleb kod kuće", "Kuhinja 24", 0.4f), video("muzika", "Džez veče uživo", "Muzički kutak", 0.75f)),
        new = listOf(video("nocna", "Grad noću u 4K", "Šetnje", null), video("mars", "Kako bi izgledao život na Marsu", "Svemir danas"), video("obala", "Jedrenje za početnike", "Na vodi"), video("koreni", "Koliba u šumi", "Napravi sam")),
    )

    private fun link(t: String, q: String, size: String, seeds: String) = StreamLink(t, q, size, seeds, "", "{}")
    private val ADDONS = listOf("Torrentio", "The Pirate Bay+", "Moj server", "Javni filmovi").map { StreamAddon(it, it, it) }

    private val OTHER = listOf(link("Izvor", "1080p", "3.1 GB", "40"))

    /** Pravi nazivi kanala samo zbog logotipa iz APK-a; emisije su izmisljene. */
    fun channels(): MediaFeed {
        val names = listOf("RTS 1", "RTS 2", "Pink", "Prva", "B92", "N1", "Happy", "Arena Sport 1", "Arena Sport 2", "HBO", "Nova S")
        val shows = listOf("Večernji dnevnik", "Koncert", "Kviz veka", "Jutarnji program", "Serija", "Pregled dana", "Tok-šou", "Derbi večeri", "Tenis", "Poslednji signal", "Magazin")
        val art = listOf("dnevnik", "muzika", "kviz", "zora", "nocna", "dnevnik", "kviz", "derbi", "tenis", "signal", "kuhinja")
        val ch = names.map { GuideChannel(it, it, com.maverick.launcher.data.logoFile(it)) }
        val f = liveFeed(TvGuide(ch, names.mapIndexed { i, n -> GuideProgram(n, NOW - min(10 + 5 * i), NOW + min(60), shows[i], "Magazin", "art:" + art[i], "Opis emisije iz TV vodiča.") }), NOW, Providers.EON, emptyList(), setOf("RTS 1"))
        return f.copy(channels = f.channels.filter { it.title == "channels" } + f.channels.filter { it.title == "now" })
    }

    fun logo(item: ContentItem): ImageBitmap? = item.logoUrl?.let { n ->
        cache.getOrPut("logo/$n") { java.io.File("src/main/assets/logos/$n").takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path)?.asImageBitmap() } }
    }

    fun videos() = tube().let { it.new + it.continueWatching }.associate {
        val id = com.maverick.launcher.data.YoutubeSource.videoId(it) ?: it.id
        id to com.maverick.launcher.data.YoutubeSource.Video(
            id, it.subtitle, "248 hilj. pratilaca", "1.204.518 pregleda", "14. 11. 2026.", "pre mesec dana", "36 hilj.", "18:42",
            "Šetnja kroz grad posle kiše, bez muzike i bez reči, samo zvuk ulice. Snimljeno u jednom kadru, od reke do starog trga.  00:00 Most  04:10 Kej  09:35 Stari trg  15:20 Pogled sa tvrđave. Novi snimak svakog petka.",
        )
    }

    fun details() = mapOf("tt0" to com.maverick.launcher.data.CinemetaSource.Meta(
        "tt0", ContentType.MOVIE, "", null, null, null, genres = listOf("Sci-Fi", "Adventure"), country = "Srbija",
        cast = listOf("Ana Primer", "Marko Probni", "Iva Uzorak", "Petar Test"), director = listOf("Jovan Izmišljeni"),
    ))

    fun search() = (movies().new + movies().popular).map { com.maverick.launcher.data.SearchResult(it, Providers.STREMIO) }

    fun movieWindow() = StreamWindow(
        HORIZON, addons = ADDONS, addon = ADDONS[0],
        links = mapOf(ADDONS[0].url to listOf(
            link("Zvezdani.horizont.2026.2160p.WEB.HDR.x265", "4K", "18.4 GB", "312"), link("Zvezdani.horizont.2026.2160p.WEB.x265", "4K", "12.1 GB", "188"),
            link("Zvezdani.horizont.2026.1080p.BluRay.x264", "1080p", "9.7 GB", "540"), link("Zvezdani.horizont.2026.1080p.WEB.x264", "1080p", "4.2 GB", "961"),
            link("Zvezdani.horizont.2026.720p.WEB.x264", "720p", "1.9 GB", "274"), link("Zvezdani.horizont.2026.480p", "480p", "0.8 GB", "66"),
        ), ADDONS[1].url to OTHER, ADDONS[2].url to OTHER, ADDONS[3].url to emptyList()),
    )

    fun seriesWindow(): StreamWindow {
        val names = listOf("Povratak", "Stara kuća", "Svedok", "Most", "Tragovi", "Priznanje")
        val eps = (1..3).flatMap { s -> names.mapIndexed { i, n -> Episode("tt0:$s:${i + 1}", s, i + 1, n, null) } }
        return StreamWindow(
            INSPECTOR, addons = ADDONS, addon = ADDONS[1], episodes = eps, season = 1, episode = eps[3],
            links = mapOf(ADDONS[1].url to listOf(
                link("Inspektor.S01E04.1080p.WEB.x264", "1080p", "2.6 GB", "431"), link("Inspektor.S01E04.2160p.WEB.HDR.x265", "4K", "6.3 GB", "120"),
                link("Inspektor.S01E04.720p.WEB.x264", "720p", "1.1 GB", "208"), link("Inspektor.S01.KOMPLET.1080p", "1080p", "18.9 GB", "77"),
            ), ADDONS[0].url to OTHER),
        )
    }
}
