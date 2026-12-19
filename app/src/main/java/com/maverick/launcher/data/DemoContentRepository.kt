package com.maverick.launcher.data

import com.maverick.launcher.data.ContentType.MOVIE
import com.maverick.launcher.data.ContentType.MUSIC
import com.maverick.launcher.data.ContentType.SERIES
import com.maverick.launcher.data.ContentType.VIDEO
import com.maverick.launcher.data.DemoProviders.KABL
import com.maverick.launcher.data.DemoProviders.FLIXWAVE
import com.maverick.launcher.data.DemoProviders.LUMEN
import com.maverick.launcher.data.DemoProviders.MELODIA
import com.maverick.launcher.data.DemoProviders.NOVA
import com.maverick.launcher.data.DemoProviders.ORBIT
import com.maverick.launcher.data.DemoProviders.PRISM
import com.maverick.launcher.data.DemoProviders.RADIOLOOP
import com.maverick.launcher.data.DemoProviders.STREAMLY
import com.maverick.launcher.data.DemoProviders.TUBE
import com.maverick.launcher.data.DemoProviders.TUBEBOX
import com.maverick.launcher.data.DemoProviders.KADAR
import com.maverick.launcher.data.DemoProviders.VISTA
import com.maverick.launcher.data.DemoProviders.WAVELET
import com.maverick.launcher.data.Providers.CINEMA

/**
 * Izmisljeni servisi za javne slike (bez pravih brendova). Paketi su lazni; [Providers.CINEMA] ostaje.
 */
object DemoProviders {
    val STREAMLY = Provider("streamly", "Streamly", "Streamly", 0xFF7B5BF5, packageNames = listOf("demo.streamly"))
    val FLIXWAVE = Provider("flixwave", "FlixWave", "FLIXWAVE", 0xFFD7263D, packageNames = listOf("demo.flixwave"))
    val ORBIT = Provider("orbit", "Orbit+", "Orbit+", 0xFF2D6CDF, packageNames = listOf("demo.orbit"))
    val NOVA = Provider("nova", "Nova Play", "nova", 0xFF3A2BD8, packageNames = listOf("demo.nova"))
    val PRISM = Provider("prism", "Prism TV", "prism", 0xFF26282C, packageNames = listOf("demo.prism"))
    val LUMEN = Provider("lumen", "Lumen", "lumen", 0xFF2FD3A0, textColor = 0xFF0B0B0B, packageNames = listOf("demo.lumen"))
    val KABL = Provider("kabl", "KablTV", "KablTV", 0xFF00A0DF, packageNames = listOf("demo.kabltv"))
    val VISTA = Provider("vista", "Vista", "Vista", 0xFF6C3BD1, packageNames = listOf("demo.vista"))
    val KADAR = Provider("kadar", "Kadar", "Kadar", 0xFFFF6A00, packageNames = listOf("demo.kadar"))
    val TUBE = Provider("viewtube", "ViewTube", "ViewTube", 0xFFE53935, packageNames = listOf("demo.viewtube"))
    val TUBEBOX = Provider("tubebox", "TubeBox", "TubeBox", 0xFF455A64, packageNames = listOf("demo.tubebox"))
    val WAVELET = Provider("wavelet", "Wavelet", "Wavelet", 0xFF1DB98A, textColor = 0xFF0B0B0B, packageNames = listOf("demo.wavelet"))
    val MELODIA = Provider("melodia", "Melodia", "melodia", 0xFFA238FF, packageNames = listOf("demo.melodia"))
    val RADIOLOOP = Provider("radioloop", "RadioLoop", "RadioLoop", 0xFF14D8CC, textColor = 0xFF0B0B0B, packageNames = listOf("demo.radioloop"))
}

/** Demo podaci (screenshot testovi / razvoj UI-ja bez uredjaja). Sve je izmisljeno: naslovi, izvodjaci, servisi. */
class DemoContentRepository : ContentRepository {

    override suspend fun feed(tab: MediaTab, settings: LauncherSettings, installed: Map<String, String>) = feedNow(tab)
    override suspend fun search(query: String, settings: LauncherSettings, installed: Map<String, String>) = searchNow(query)
    override suspend fun music(settings: LauncherSettings, installed: Map<String, String>) = musicNow()
    override suspend fun searchMusic(query: String, settings: LauncherSettings, installed: Map<String, String>) =
        musicNow().let { listOfNotNull(it.nowPlaying) + it.recent + it.playlists + it.genres }
            .filter { it.title.contains(query.trim(), true) || it.subtitle?.contains(query.trim(), true) == true }
            .map { SearchResult(it, it.source ?: it.origin) }
    override suspend fun sources(installed: Map<String, String>) = listOf(STREAMLY, TUBEBOX, FLIXWAVE, KABL, WAVELET, MELODIA)

    fun feedNow(tab: MediaTab): MediaFeed {
        val type = when (tab) { MediaTab.LIVE -> ContentType.CHANNEL; MediaTab.MOVIES -> MOVIE; MediaTab.SERIES -> SERIES; MediaTab.YOUTUBE -> VIDEO }
        val items = ITEMS.filter { it.type == type }
        return MediaFeed(
            new = items.filter { it.isNew },
            continueWatching = items.filter { it.progress != null },
            popular = items.filter { it.isPopular },
            channels = if (tab == MediaTab.MOVIES) listOf(Shelf("KablTV • Picks", CHANNEL_ITEMS, KABL)) else emptyList(),
        )
    }

    fun searchNow(query: String): List<SearchResult> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val hits = ITEMS.filter { it.title.contains(q, ignoreCase = true) }
            .flatMap { item -> item.availableOn.map { SearchResult(item, it) } }
        val yt = ContentItem(YOUTUBE_SEARCH_ID, q, VIDEO, null, TUBE, TUBEBOX)
        return hits + SearchResult(yt, TUBEBOX)
    }

    fun musicNow() = MusicFeed(
        nowPlaying = music("np", "Neon Drive", "Synthwave Radio", WAVELET, 0xFF2A0F3A, 0xFFE0407A, progress = 0.42f),
        recent = listOf(
            music("r1", "Night Circuit", "Pulse Unit", WAVELET, 0xFF1A1A1A, 0xFFB0B0B0),
            music("r2", "Paper Moon", "The Origami Band", MELODIA, 0xFF2A3A1A, 0xFFA0C060),
            music("r3", "Morning Show", "City Radio", RADIOLOOP, 0xFF0E2A3A, 0xFF60B0D0),
            music("r4", "Quiet Signals", "North Bloom", WAVELET, 0xFF1A2430, 0xFFC0D0E0),
        ),
        playlists = listOf(
            music("p1", "Night Drive", "Playlist", WAVELET, 0xFF140A2A, 0xFFE0407A),
            music("p2", "Relax & Chill", "Playlist", MELODIA, 0xFF1A2A3A, 0xFFE0B090),
            music("p3", "Retro Synth", "Playlist", WAVELET, 0xFF2A0A3A, 0xFFFF8A3C),
            music("p4", "Rock Classics", "Playlist", MELODIA, 0xFF2A1A0E, 0xFFD08040),
            music("p5", "Radio Wave", "Live", RADIOLOOP, 0xFF0A2A2A, 0xFF40D0C0),
        ),
        genres = listOf(
            music("g1", "Electronic", "New", WAVELET, 0xFF0A1A3A, 0xFF6080FF),
            music("g2", "Hip-Hop", "New", MELODIA, 0xFF3A1A0A, 0xFFFF9040),
            music("g3", "Rock & Indie", "New", WAVELET, 0xFF1A0E0E, 0xFFC04040),
            music("g4", "Pop", "New", MELODIA, 0xFF3A0A2A, 0xFFFF60B0),
            music("g5", "Jazz", "Live", RADIOLOOP, 0xFF0E2A1A, 0xFF60C090),
        ),
    )

    private fun music(id: String, title: String, sub: String, origin: Provider, c1: Long, c2: Long, progress: Float? = null) =
        ContentItem(id, title, MUSIC, null, origin, origin, palette = c1 to c2, subtitle = sub, progress = progress)

    private companion object {
        fun item(
            id: String, title: String, type: ContentType, year: Int, origin: Provider,
            available: List<Provider>, c1: Long, c2: Long,
            new: Boolean = false, popular: Boolean = false, progress: Float? = null, remaining: Int? = null, subtitle: String? = null,
        ) = ContentItem(
            id = id, title = title, type = type, year = year, origin = origin, source = available.first(), availableOn = available,
            palette = c1 to c2, subtitle = subtitle, progress = progress, remainingMinutes = remaining, isNew = new, isPopular = popular,
        )

        val CHANNEL_ITEMS = listOf(
            item("ch1", "Channel 1 — News", VIDEO, 2025, KABL, listOf(KABL), 0xFF0E1A3A, 0xFF4070C0, subtitle = "Live"),
            item("ch2", "Sport 1 HD", VIDEO, 2025, KABL, listOf(KABL), 0xFF0A2A1A, 0xFF40C070, subtitle = "Live"),
            item("ch3", "Movie Channel — Premiere", VIDEO, 2025, KABL, listOf(KABL), 0xFF2A0A0A, 0xFFC04040, subtitle = "20:00"),
        )

        val ITEMS = listOf(
            item("dune2", "Desert Crown: Part Two", MOVIE, 2024, CINEMA, listOf(STREAMLY, NOVA, KABL), 0xFF8A4B1C, 0xFFE8A54B, new = true, popular = true),
            item("rebel-ridge", "Iron Ridge", MOVIE, 2024, FLIXWAVE, listOf(STREAMLY, FLIXWAVE), 0xFF3B2A1A, 0xFFB5562B, new = true),
            item("wolfs", "Two Fixers", MOVIE, 2024, PRISM, listOf(STREAMLY, PRISM), 0xFF101820, 0xFF6B7A8F, new = true),
            item("deadpool3", "Red Masks", MOVIE, 2024, CINEMA, listOf(STREAMLY, ORBIT, KABL), 0xFF5A0F14, 0xFFE0B020, new = true),
            item("godzilla-m1", "Titan Zero", MOVIE, 2023, CINEMA, listOf(STREAMLY, FLIXWAVE, KADAR), 0xFF0F1F2E, 0xFF4E8FB0, new = true, popular = true),
            item("oppenheimer", "The Physicist", MOVIE, 2023, CINEMA, listOf(STREAMLY, ORBIT, VISTA), 0xFF2B1A12, 0xFFD9622B, popular = true, progress = 0.62f, remaining = 68),
            item("flower-moon", "Moonlit Prairie", MOVIE, 2023, PRISM, listOf(STREAMLY, PRISM), 0xFF3A1F1A, 0xFF9C6B3C, progress = 0.3f, remaining = 145),
            item("tomorrow-war", "Future Front", MOVIE, 2021, ORBIT, listOf(STREAMLY, ORBIT), 0xFF2A2F3A, 0xFF7FA6C9, progress = 0.85f, remaining = 21),
            item("glass-onion", "The Mirror House", MOVIE, 2022, FLIXWAVE, listOf(STREAMLY, FLIXWAVE), 0xFF1F6F8B, 0xFFE2B33C, popular = true),
            item("gray-man", "Silent Agent", MOVIE, 2022, FLIXWAVE, listOf(STREAMLY, FLIXWAVE), 0xFF1B2735, 0xFF5C7C99, popular = true),
            item("prey", "The Hunt", MOVIE, 2022, LUMEN, listOf(STREAMLY, ORBIT), 0xFF1E3B2B, 0xFFA8B36B, popular = true),
            item("the-boys", "Capes", SERIES, 2019, ORBIT, listOf(STREAMLY, ORBIT), 0xFF0D1B2A, 0xFFD32F2F, new = true, popular = true),
            item("severance", "Split Office", SERIES, 2022, PRISM, listOf(STREAMLY, PRISM), 0xFF0E2A3A, 0xFF8FB8C9, new = true),
            item("shogun", "Iron Samurai", SERIES, 2024, LUMEN, listOf(STREAMLY, ORBIT), 0xFF2A0F0F, 0xFFB8322A, new = true, popular = true),
            item("fallout", "Vault Born", SERIES, 2024, ORBIT, listOf(STREAMLY, ORBIT), 0xFF2C2410, 0xFFE0B23C, new = true, popular = true),
            item("andor", "Rebel Pilot", SERIES, 2022, ORBIT, listOf(STREAMLY, ORBIT), 0xFF1A1E24, 0xFFB0772F, new = true),
            item("squid-game", "Red Light Games", SERIES, 2021, FLIXWAVE, listOf(STREAMLY, FLIXWAVE), 0xFF0E3B36, 0xFFE6417A, new = true, popular = true),
            item("stranger-things", "Strange Lights", SERIES, 2016, FLIXWAVE, listOf(STREAMLY, FLIXWAVE), 0xFF3A0B0B, 0xFFD8302F, popular = true, progress = 0.4f, remaining = 41, subtitle = "S04E03"),
            item("tlou", "The Last Road", SERIES, 2023, NOVA, listOf(STREAMLY, NOVA, KABL), 0xFF22301F, 0xFF8C9A5B, progress = 0.7f, remaining = 18, subtitle = "S01E06"),
            item("hotd", "Dragon Throne", SERIES, 2022, NOVA, listOf(STREAMLY, NOVA, VISTA), 0xFF1A0E0A, 0xFFB5481F, progress = 0.15f, remaining = 58, subtitle = "S02E01"),
            item("slow-horses", "Quiet Spies", SERIES, 2022, PRISM, listOf(STREAMLY, PRISM), 0xFF1F1F1A, 0xFF8F8A5A, progress = 0.5f, remaining = 26, subtitle = "S04E02"),
            item("the-bear", "Kitchen Fire", SERIES, 2022, LUMEN, listOf(STREAMLY, ORBIT), 0xFF1E2A33, 0xFF6FA0C8, popular = true),
            item("wednesday", "Raven Academy", SERIES, 2022, FLIXWAVE, listOf(STREAMLY, FLIXWAVE), 0xFF101010, 0xFF6A5ACD, popular = true),
            item("yt-launcher", "Building a TV launcher from scratch", VIDEO, 2025, TUBE, listOf(TUBEBOX), 0xFF14213D, 0xFF3D8BFF, new = true, subtitle = "Dev Workshop"),
            item("yt-kopaonik", "Mountains from Above", VIDEO, 2025, TUBE, listOf(TUBEBOX), 0xFF1D3B2A, 0xFFA7D3E8, new = true, popular = true, subtitle = "Drone View"),
            item("yt-projektor", "How to Pick a Projector", VIDEO, 2025, TUBE, listOf(TUBEBOX), 0xFF202020, 0xFF8A8A8A, new = true, subtitle = "Tech Lab"),
            item("yt-beograd", "History of Old Cities", VIDEO, 2025, TUBE, listOf(TUBEBOX), 0xFF3B2A1E, 0xFFD9A066, new = true, popular = true, subtitle = "Tales from the Past"),
            item("yt-pljeskavica", "The Perfect Burger", VIDEO, 2024, TUBE, listOf(TUBEBOX), 0xFF3A1A0E, 0xFFE07A3C, popular = true, progress = 0.35f, remaining = 9, subtitle = "Kitchen 24"),
            item("yt-trikovi", "10 Tricks for Android TV", VIDEO, 2024, TUBE, listOf(TUBEBOX), 0xFF101A2A, 0xFF5AC8FA, progress = 0.6f, remaining = 5, subtitle = "Tech Lab"),
            item("yt-jazz", "Live Jazz Evening", VIDEO, 2024, TUBE, listOf(TUBEBOX), 0xFF1A102A, 0xFFB06AE0, popular = true, subtitle = "Music Corner"),
        )
    }
}
