package com.maverick.launcher.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Svi izvori sadrzaja za Bioskop, Muziku i pretragu. [installed] = paket -> ime instaliranih aplikacija. */
interface ContentRepository {
    /** Sadrzaj jednog servisa (podmeni ispod Filmova/Serija): popularno, novo i po zanrovima. */
    suspend fun serviceFeed(tab: MediaTab, service: StreamingService, settings: LauncherSettings, installed: Map<String, String>): MediaFeed = MediaFeed()
    suspend fun feed(tab: MediaTab, settings: LauncherSettings, installed: Map<String, String>): MediaFeed
    /** Dopuni originale (TVmaze/Wikidata) za stavke koje ih jos nemaju. */
    suspend fun resolveOrigins(feed: MediaFeed): MediaFeed = feed
    /** Sledeci upit cita kanale iznova. */
    fun invalidate() {}
    suspend fun search(query: String, settings: LauncherSettings, installed: Map<String, String>): List<SearchResult>
    /** Rezultati cim stignu: prvo katalog, pa dopuna (aplikacije, originalni servis). */
    fun searchFlow(kind: SearchKind, query: String, settings: LauncherSettings, installed: Map<String, String>): Flow<List<SearchResult>> =
        flow { emit(search(query, settings, installed)) }
    /** Glumci, rezija, drzava... za info panel. */
    suspend fun details(item: ContentItem): CinemetaSource.Meta? = null
    /** Pregledi, datum, kanal... YouTube snimka, za info panel. */
    suspend fun video(id: String, language: Language): YoutubeSource.Video? = null
    suspend fun music(settings: LauncherSettings, installed: Map<String, String>): MusicFeed
    /** Pretraga muzike (sa telefona): sadrzaj muzickih aplikacija, radio stanice, "pusti u aplikaciji X". */
    suspend fun searchMusic(query: String, settings: LauncherSettings, installed: Map<String, String>): List<SearchResult> = emptyList()
    /** Aplikacije koje zaista daju sadrzaj (za podesavanja feed-a i pretrage). */
    suspend fun sources(installed: Map<String, String>): ContentSources
    /** Aplikacije koje mogu da daju muzicki feed (prvo muzicke), za izbor na ekranu Muzika. */
    suspend fun musicCandidates(installed: Map<String, String>): List<String> =
        Providers.MUSIC.flatMap { it.packageNames }.filter { it in installed }
}

/** Aplikacije ponudjene u Podesavanja -> Sadrzaj: [feed] za Filmove i Serije, [search] za pretragu. */
data class ContentSources(val feed: List<Provider> = emptyList(), val search: List<Provider> = emptyList())

/** Rezultat "pusti upit u muzickoj aplikaciji" (id = prefiks + paket). */
const val MUSIC_SEARCH_PREFIX = "msearch:"

/** Muzika: nazivi kanala sa istorijom slusanja; istorija prikazuje sada + najmanje 4. */
private val MUSIC_HISTORY_NAMES = listOf("recent", "history", "istorija", "nedavno", "jump back", "played", "listen again", "continue")
const val MUSIC_HISTORY_MIN = 4
const val MUSIC_HISTORY_MAX = 8

class RealContentRepository(context: Context) : ContentRepository {
    private val pm = context.packageManager
    private val tv = TvProviderSource(context, LocalAdb.get(context))
    private val cinemeta = CinemetaSource()
    private val youtube = YoutubeSource()
    private val ytHistory = YoutubeHistory(context)
    private val origins = OriginResolver(context)
    /** Zanr po IMDb id-u (trajni kes, da se ne trazi ponovo). */
    private val genrePrefs = context.getSharedPreferences("genres", Context.MODE_PRIVATE)

    override suspend fun feed(tab: MediaTab, settings: LauncherSettings, installed: Map<String, String>): MediaFeed =
        // TV uzivo pravi LiveTvSource (vodic), ne ovaj repozitorijum.
        if (tab == MediaTab.LIVE) MediaFeed() else if (tab == MediaTab.YOUTUBE) youtubeFeed(settings, installed) else coroutineScope {
            val type = if (tab == MediaTab.MOVIES) ContentType.MOVIE else ContentType.SERIES
            val year = Calendar.getInstance().get(Calendar.YEAR)
            val newest = async {
                runCatching {
                    val a = cinemeta.newest(type, year)
                    if (a.size < 10) a + cinemeta.newest(type, year - 1) else a
                }.getOrDefault(emptyList())
            }
            val popular = async { runCatching { cinemeta.popular(type) }.getOrDefault(emptyList()) }
            val allChannels = async(Dispatchers.IO) {
                tv.channels(installed).filter { ch ->
                    val p = Providers.forPackage(ch.packageName)
                    allowed(p, settings.feedExcluded) && p != Providers.SMARTTUBE && !isMusic(ch)
                }
            }
            val cont = async {
                val fromChannels = if (settings.feedWatchNext) allChannels.await().filter { it.isContinue }.flatMap { it.programs } else emptyList()
                (continueWatching(settings, installed) + fromChannels)
                    .distinctBy { it.imdbId ?: it.title.lowercase() }
                    .filter { it.type == type || (type == ContentType.MOVIE && it.type == ContentType.VIDEO) }
            }
            val channels = async {
                allChannels.await().filter { ch ->
                    !ch.isContinue &&
                        (ch.dominantType == type || (type == ContentType.MOVIE && ch.dominantType in listOf(ContentType.VIDEO, ContentType.CHANNEL)))
                }
            }
            val n = newest.await().take(20).map { it.toItem(isNew = true) }
            val p = popular.await().take(20).map { it.toItem(isPopular = true) }
            val c = cont.await()
            val resolved = withCachedOrigins(n + p + c)
            MediaFeed(
                new = resolved.subList(0, n.size),
                popular = resolved.subList(n.size, n.size + p.size),
                continueWatching = resolved.subList(n.size + p.size, resolved.size),
                channels = channels.await().map { Shelf(it.name, it.programs, Providers.forPackage(it.packageName, installed[it.packageName])) },
            )
        }

    override suspend fun serviceFeed(tab: MediaTab, service: StreamingService, settings: LauncherSettings, installed: Map<String, String>): MediaFeed {
        val type = if (tab == MediaTab.SERIES) ContentType.SERIES else ContentType.MOVIE
        val metas = cinemeta.service(type, service.code)
        // Kanali same aplikacije servisa (ako je instalirana i objavljuje ih) idu posle kataloga.
        val own = runCatching { tv.channels(installed) }.getOrDefault(emptyList())
            .filter { it.packageName in service.provider.packageNames && allowed(service.provider, settings.feedExcluded) }
            .map { Shelf(it.name, it.programs, service.provider) }
        return serviceShelves(metas, service, Calendar.getInstance().get(Calendar.YEAR)) { it.toItem().copy(origin = service.provider) }
            .let { it.copy(channels = it.channels + own) }
    }

    /** YouTube tab = sadrzaj iz SmartTube-a (Watch Next + njegovi kanali). */
    /** Aplikacija za YouTube: izbor korisnika, inace SmartTube. */
    private fun youtubeProvider(settings: LauncherSettings, installed: Map<String, String>): Provider =
        settings.youtubeApp?.let { Providers.forPackage(it, installed[it]) } ?: Providers.SMARTTUBE

    private suspend fun youtubeFeed(settings: LauncherSettings, installed: Map<String, String>): MediaFeed = withContext(Dispatchers.IO) {
        val yt = youtubeProvider(settings, installed)
        val isSmartTube = { pkg: String? -> pkg != null && pkg in yt.packageNames }
        fun ContentItem.asYoutube() = copy(origin = Providers.YOUTUBE, source = yt, availableOn = listOf(yt))
        val all = tv.channels(installed).filter { isSmartTube(it.packageName) }
        val (history, channels) = all.partition { it.isContinue }
        val cont = if (settings.feedWatchNext) {
            tv.watchNext(installed).filter { isSmartTube(it.launchPackage) } + history.flatMap { it.programs }
        } else emptyList()
        // SmartTube: Subscriptions -> Novo, Recommended -> Popularno, History -> Nastavi da gledas.
        val subs = channels.firstOrNull { it.name.contains("subscr", true) } ?: channels.getOrNull(0)
        val rec = channels.firstOrNull { it.name.contains("recommend", true) && it != subs } ?: channels.firstOrNull { it != subs }
        val ytOf = { i: ContentItem -> YoutubeSource.videoId(i) }
        val novo = (subs?.programs.orEmpty().ifEmpty { rec?.programs.orEmpty() }).map { it.asYoutube() }
        val recPrograms = if (subs?.programs.isNullOrEmpty()) emptyList() else rec?.programs.orEmpty().map { it.asYoutube() }
        val local = if (settings.feedWatchNext) ytHistory.list() else emptyList()
        val watched = (cont.map { it.asYoutube() } + local.map { YoutubeSource.item(it, yt) }).distinctBy { ytOf(it) ?: it.id }
        val shown = HashSet<String>().apply { (novo + watched + recPrograms).forEach { i -> ytOf(i)?.let(::add) } }
        fun fresh(list: List<YoutubeSource.Related>, max: Int) =
            list.filter { shown.add(it.videoId) }.take(max).map { YoutubeSource.item(it, yt) }
        // Preporuceno: slicni snimci prvih snimaka iz "Novo" (izmesani), zatim "Slicno kao" za poslednje gledane.
        // "Slicno kao": poslednja 2 gledana; dok istorije nema, snimci iz "Novo" posle prva 3.
        val likeSeeds = (watched + novo.drop(3)).filter { ytOf(it) != null }.distinctBy { ytOf(it) }.take(2)
        val related = coroutineScope {
            (novo.take(3) + likeSeeds).mapNotNull(ytOf).distinct()
                .map { id -> async { id to runCatching { youtube.related(id) }.getOrDefault(emptyList()) } }.awaitAll().toMap()
        }
        val seeds = novo.take(3).mapNotNull(ytOf)
        val mixed = buildList {
            val lists = seeds.mapNotNull { related[it] }
            for (i in 0 until (lists.maxOfOrNull { it.size } ?: 0)) lists.forEach { l -> l.getOrNull(i)?.let(::add) }
        }
        val recommended = recPrograms + fresh(mixed, 20)
        val moreLike = likeSeeds.mapNotNull { w ->
            val items = fresh(related[ytOf(w)].orEmpty(), 15)
            if (items.size < 4) null else Shelf(w.title, items, yt, moreLike = true)
        }
        MediaFeed(
            new = novo,
            continueWatching = watched,
            popular = recommended,
            channels = moreLike + (channels - setOfNotNull(subs, rec)).filter { it.programs.isNotEmpty() }
                .map { ch -> Shelf(ch.name, ch.programs.map { it.asYoutube() }, yt) },
        )
    }

    private suspend fun continueWatching(settings: LauncherSettings, installed: Map<String, String>): List<ContentItem> =
        if (!settings.feedWatchNext) emptyList()
        else tv.watchNext(installed)
            .filter { it.source?.let { p -> allowed(p, settings.feedExcluded) } ?: true }
            .filter { it.launchPackage !in Providers.SMARTTUBE.packageNames }
            .filter { it.type != ContentType.MUSIC && it.launchPackage?.let(::isMusicApp) != true }

    override suspend fun search(query: String, settings: LauncherSettings, installed: Map<String, String>): List<SearchResult> = coroutineScope {
        val q = query.trim()
        if (q.length < 2) return@coroutineScope emptyList()
        val excluded = settings.searchExcluded
        val catalog = async {
            if (!allowed(Providers.STREMIO, excluded)) return@async emptyList()
            val movies = async { runCatching { cinemeta.search(ContentType.MOVIE, q) }.getOrDefault(emptyList()) }
            val series = async { runCatching { cinemeta.search(ContentType.SERIES, q) }.getOrDefault(emptyList()) }
            withOrigins((movies.await().take(8) + series.await().take(8)).map { it.toItem() })
        }
        val apps = async(Dispatchers.IO) {
            (tv.watchNext(installed) + tv.channels(installed).flatMap { it.programs })
                .filter { it.title.contains(q, ignoreCase = true) && (it.source?.let { p -> allowed(p, excluded) } ?: true) }
                .distinctBy { it.title.lowercase() to it.source?.id }
                .take(20)
        }
        val results = mutableListOf<SearchResult>()
        catalog.await().forEach { item ->
            results += SearchResult(item, Providers.STREMIO)
            val origin = item.origin
            if (origin.packageNames.any { it in installed } && allowed(origin, excluded) && origin != Providers.STREMIO) {
                results += SearchResult(item, origin)
            }
        }
        apps.await().forEach { item -> results += SearchResult(item, item.source ?: item.origin) }
        val yt = youtubeProvider(settings, installed)
        val smartTube = yt.packageNames.firstOrNull { it in installed }
        if (smartTube != null) {
            results += SearchResult(
                ContentItem(
                    id = YOUTUBE_SEARCH_ID,
                    title = q,
                    type = ContentType.VIDEO,
                    year = null,
                    origin = Providers.YOUTUBE,
                    source = yt,
                    launchUri = "https://www.youtube.com/results?search_query=${Http.encode(q)}",
                    launchPackage = smartTube,
                ),
                yt,
            )
        }
        results
    }

    override suspend fun details(item: ContentItem): CinemetaSource.Meta? = item.imdbId?.let { cinemeta.details(item.type, it) }

    override suspend fun video(id: String, language: Language): YoutubeSource.Video? = withContext(Dispatchers.IO) {
        youtube.video(id, if (language == Language.SR) "sr-Latn" else "en")
    }

    override fun searchFlow(kind: SearchKind, query: String, settings: LauncherSettings, installed: Map<String, String>): Flow<List<SearchResult>> = channelFlow {
        val q = query.trim()
        if (q.length < 2) { send(emptyList()); return@channelFlow }
        val excluded = settings.searchExcluded
        if (kind == SearchKind.ALL) { send(search(query, settings, installed)); return@channelFlow }
        if (kind == SearchKind.TUBE) {
            val yt = youtubeProvider(settings, installed)
            val videos = withContext(Dispatchers.IO) { youtube.search(q) }
            send(videos.map { SearchResult(YoutubeSource.item(it, yt), yt) })
            return@channelFlow
        }
        val type = if (kind == SearchKind.SERIES) ContentType.SERIES else ContentType.MOVIE
        // Sve ide redom na istoj niti (korutine collectora), samo mreza radi u pozadini.
        var catalog = emptyList<ContentItem>()
        var fromApps = emptyList<ContentItem>()
        suspend fun push() = send(buildList {
            catalog.forEach { item ->
                add(SearchResult(item, Providers.STREMIO))
                val o = item.origin
                if (o.packageNames.any { it in installed } && allowed(o, excluded) && o != Providers.STREMIO) add(SearchResult(item, o))
            }
            fromApps.forEach { add(SearchResult(it, it.source ?: it.origin)) }
        })
        launch {
            val found = runCatching {
                withContext(Dispatchers.IO) {
                    (tv.watchNext(installed) + tv.channels(installed).flatMap { it.programs })
                        .filter { it.type == type && it.title.contains(q, ignoreCase = true) && (it.source?.let { p -> allowed(p, excluded) } ?: true) }
                        .distinctBy { it.title.lowercase() to it.source?.id }.take(20)
                }
            }.getOrDefault(emptyList())
            if (found.isNotEmpty()) { fromApps = found; push() }
        }
        if (allowed(Providers.STREMIO, excluded)) {
            catalog = cinemeta.search(type, q).map { it.toItem() }
            push()
            // Na kom servisu je naslov (TVmaze / Wikidata) ume da traje: stize naknadno, rezultati su vec na ekranu.
            val named = withOrigins(catalog.take(12)) + catalog.drop(12)
            if (named != catalog) { catalog = named; push() }
        }
    }

    override suspend fun music(settings: LauncherSettings, installed: Map<String, String>): MusicFeed = withContext(Dispatchers.IO) {
        // Muzika je potpuno odvojena od Bioskopa: samo muzicke aplikacije, nikad video servisi.
        val chosen = settings.musicFeedApps
        val channels = tv.channels(installed).filter { isMusic(it) && (chosen == null || it.packageName in chosen) }
            .map { ch -> ch.copy(programs = ch.programs.map { it.asMusic() }) }
        val recent = tv.watchNext(installed).filter { item ->
            val pkg = item.launchPackage
            pkg != null && !isVideoApp(pkg) && (item.type == ContentType.MUSIC || isMusicApp(pkg)) && (chosen == null || pkg in chosen)
        }.map { it.asMusic() }
        // Istorija: Watch Next (obicno samo 1 stavka po aplikaciji) + kanali tipa "Recently played"/"History".
        // VM je spaja sa sacuvanom istorijom i dopunjuje do minimuma (LauncherViewModel.withHistory).
        val (historyCh, other) = channels.partition { ch -> MUSIC_HISTORY_NAMES.any { ch.name.contains(it, ignoreCase = true) } }
        val history = (recent + historyCh.flatMap { it.programs }).distinctBy { it.id }
        MusicFeed(
            nowPlaying = history.firstOrNull(),
            recent = history.drop(1).take(MUSIC_HISTORY_MAX),
            playlists = other.firstOrNull()?.programs.orEmpty(),
            genres = other.drop(1).flatMap { it.programs }.take(16),
        )
    }

    override suspend fun searchMusic(query: String, settings: LauncherSettings, installed: Map<String, String>): List<SearchResult> = coroutineScope {
        val q = query.trim()
        if (q.length < 2) return@coroutineScope emptyList()
        val radios = async(Dispatchers.IO) { runCatching { RadioSource.search(q) }.getOrDefault(emptyList()) }
        val apps = (settings.musicFeedApps ?: musicCandidates(installed).toSet()).filter { it in installed && !isVideoApp(it) }
        val content = withContext(Dispatchers.IO) {
            (tv.watchNext(installed) + tv.channels(installed).filter { isMusic(it) }.flatMap { it.programs })
                .filter { i -> i.launchPackage.let { it != null && it in apps } }
                .filter { it.title.contains(q, true) || it.subtitle?.contains(q, true) == true }
                .distinctBy { it.title.lowercase() to it.launchPackage }
                .take(12).map { it.asMusic() }
        }
        // "Pusti <upit> u Spotify-u" = MEDIA_PLAY_FROM_SEARCH (aplikacija sama nadje i pusti).
        val playIn = apps.map { pkg ->
            val p = Providers.forPackage(pkg, installed[pkg])
            ContentItem(id = MUSIC_SEARCH_PREFIX + pkg, title = q, type = ContentType.MUSIC, year = null, origin = p, source = p, launchPackage = pkg)
        }
        (content + radios.await() + playIn).map { SearchResult(it, it.source ?: it.origin) }
    }

    override suspend fun sources(installed: Map<String, String>): ContentSources = withContext(Dispatchers.IO) {
        // Aplikacije koje objavljuju kanale / Watch Next; muzika i Tube imaju svoja podesavanja.
        val publishing = (tv.watchNext(installed).mapNotNull { it.launchPackage } + tv.channels(installed).map { it.packageName })
            .distinct().filter { !isMusicApp(it) }.map { Providers.forPackage(it, installed[it]) }.distinctBy { it.id } - Providers.SMARTTUBE
        // U pretrazi se naslov nudi i u instaliranom servisu na kom je izasao.
        val services = StreamingService.entries.map { it.provider }.filter { p -> p.packageNames.any { it in installed } }
        ContentSources(feed = publishing, search = (listOf(Providers.STREMIO) + services + publishing).distinctBy { it.id })
    }

    override suspend fun musicCandidates(installed: Map<String, String>): List<String> = withContext(Dispatchers.IO) {
        // Samo muzicke aplikacije (poznate, kategorija "Audio" ili kanali sa muzikom); video servisi nikad.
        val fromChannels = tv.channels(installed).filter { isMusic(it) }.map { it.packageName }
        val fromWatchNext = tv.watchNext(installed).filter { it.type == ContentType.MUSIC }.mapNotNull { it.launchPackage }
        val installedMusic = installed.keys.filter { isMusicApp(it) }
        (Providers.MUSIC.flatMap { it.packageNames } + fromChannels + fromWatchNext + installedMusic)
            .distinct().filter { it in installed && !isVideoApp(it) }
    }

    override fun invalidate() = tv.invalidate()

    override suspend fun resolveOrigins(feed: MediaFeed): MediaFeed {
        val all = withGenres(feed.new + feed.continueWatching + feed.popular)
        val r = if (all.none { it.imdbId != null && it.origin == Providers.UNKNOWN }) all else withOrigins(all)
        val a = feed.new.size
        val b = a + feed.continueWatching.size
        return feed.copy(new = r.subList(0, a), continueWatching = r.subList(a, b), popular = r.subList(b, r.size))
    }

    /** Dopuni zanr stavkama koje imaju samo IMDb id (Cinemeta meta, max 6 istovremeno, kes na disku). */
    private suspend fun withGenres(items: List<ContentItem>): List<ContentItem> = coroutineScope {
        val missing = items.filter { it.genre == null && it.imdbId != null }.distinctBy { it.imdbId }
        val gate = kotlinx.coroutines.sync.Semaphore(6)
        val found = missing.map { i ->
            async {
                val id = i.imdbId!!
                genrePrefs.getString(id, null)?.let { return@async id to it }
                gate.withPermit {
                    runCatching { cinemeta.genreOf(i.type, id) }.getOrNull()?.also { genrePrefs.edit().putString(id, it).apply() }
                }?.let { id to it }
            }
        }.awaitAll().filterNotNull().toMap()
        items.map { i -> if (i.genre == null) found[i.imdbId]?.let { i.copy(genre = it) } ?: i else i }
    }

    private fun withCachedOrigins(items: List<ContentItem>): List<ContentItem> {
        val map = origins.cached(items.mapNotNull { it.imdbId })
        return items.map { i ->
            val o = map[i.imdbId]?.let { i.copy(origin = it) } ?: i
            if (o.genre == null && o.imdbId != null) genrePrefs.getString(o.imdbId, null)?.let { o.copy(genre = it) } ?: o else o
        }
    }

    private suspend fun withOrigins(items: List<ContentItem>): List<ContentItem> {
        val ids = items.mapNotNull { i -> i.imdbId?.let { it to i.type } }
        if (ids.isEmpty()) return items
        val map = runCatching { origins.resolve(ids) }.getOrDefault(emptyMap())
        return items.map { i -> map[i.imdbId]?.let { i.copy(origin = it) } ?: i }
    }

    private fun CinemetaSource.Meta.toItem(isNew: Boolean = false, isPopular: Boolean = false) = ContentItem(
        id = imdbId,
        title = name,
        type = type,
        year = year,
        origin = Providers.UNKNOWN,
        source = Providers.STREMIO,
        imageUrl = background ?: poster,
        imdbId = imdbId,
        launchUri = "stremio:///detail/${if (type == ContentType.SERIES) "series" else "movie"}/$imdbId",
        isNew = isNew,
        isPopular = isPopular,
        genre = genre,
        description = description,
        rating = rating,
        runtime = runtime,
    )

    private fun isMusic(ch: TvChannel) =
        !isVideoApp(ch.packageName) && (ch.dominantType == ContentType.MUSIC || isMusicApp(ch.packageName))

    /** Muzicka aplikacija: poznata (Spotify, Deezer...) ili Android kategorija "Audio". */
    private fun isMusicApp(pkg: String): Boolean =
        Providers.MUSIC.any { pkg in it.packageNames } ||
            (!isVideoApp(pkg) && runCatching { pm.getApplicationInfo(pkg, 0).category == android.content.pm.ApplicationInfo.CATEGORY_AUDIO }.getOrDefault(false))

    private fun isVideoApp(pkg: String) = Providers.VIDEO.any { pkg in it.packageNames }

    /** Muzicka stavka: oznaka i pustanje uvek iz aplikacije iz koje dolazi (Spotify, Deezer...). */
    private fun ContentItem.asMusic() = copy(type = ContentType.MUSIC, origin = source ?: origin, imdbId = null)

    private fun allowed(p: Provider, excluded: Set<String>) = p.id !in excluded
}
