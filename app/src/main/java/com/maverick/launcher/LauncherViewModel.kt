package com.maverick.launcher

import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import com.maverick.launcher.ui.i18n.SetupStrings

import android.content.pm.PackageManager
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.maverick.launcher.data.AppInfo
import com.maverick.launcher.data.AppRepository
import com.maverick.launcher.data.BluetoothStatus
import com.maverick.launcher.data.ContentRepository
import com.maverick.launcher.data.DockMode
import com.maverick.launcher.data.IconPack
import com.maverick.launcher.data.IconPackRepository
import com.maverick.launcher.data.LauncherSettings
import com.maverick.launcher.data.LauncherSystem
import com.maverick.launcher.data.LocalAdb
import com.maverick.launcher.data.FeedCache
import com.maverick.launcher.data.MediaFeed
import com.maverick.launcher.data.MediaTab
import com.maverick.launcher.data.MusicFeed
import com.maverick.launcher.data.isRadio
import com.maverick.launcher.data.NetworkStatus
import com.maverick.launcher.data.RealContentRepository
import com.maverick.launcher.data.SearchResult
import com.maverick.launcher.data.SettingsRepository
import com.maverick.launcher.data.SystemState
import com.maverick.launcher.data.SystemStatusRepository
import com.maverick.launcher.data.TvProviderSource
import com.maverick.launcher.data.Weather
import com.maverick.launcher.data.WeatherRepository
import com.maverick.launcher.ui.Screen
import com.maverick.launcher.ui.StreamWindow
import com.maverick.launcher.data.ContentSources
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.StreamingService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import com.maverick.launcher.ui.IconOption
import com.maverick.launcher.ui.AppPickerKind
import com.maverick.launcher.ui.AppPickerRequest
import com.maverick.launcher.ui.IconPicker
import com.maverick.launcher.ui.PinMode
import com.maverick.launcher.ui.PinRequest
import com.maverick.launcher.data.BatteryStatus
import com.maverick.launcher.data.DeviceState
import com.maverick.launcher.data.Profile
import com.maverick.launcher.data.fitBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.maverick.launcher.ui.SystemActionState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class LauncherViewModel(private val app: Application) : AndroidViewModel(app) {

    private val settingsRepository = SettingsRepository.get(app)
    private val iconPackRepository = IconPackRepository(app)
    private val appRepository = AppRepository(app, iconPackRepository)
    private val weatherRepository = WeatherRepository(app)
    private val statusRepository = SystemStatusRepository(app)
    private val contentRepository: ContentRepository = RealContentRepository(app)
    private val adb = LocalAdb.get(app)
    private val tvProvider = TvProviderSource(app, adb)

    val settings: StateFlow<LauncherSettings> = settingsRepository.settings

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()
    private val installed = _apps.map { list -> list.associate { it.packageName to it.label } }.distinctUntilChanged()

    private val _screen = MutableStateFlow(Screen.MEDIA)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _dockVisible = MutableStateFlow(false)
    val dockVisible: StateFlow<Boolean> = _dockVisible.asStateFlow()

    private val _weather = MutableStateFlow<Weather?>(null)
    val weather: StateFlow<Weather?> = _weather.asStateFlow()

    val network: StateFlow<NetworkStatus> = statusRepository.network()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), statusRepository.currentNetwork())

    val bluetooth: StateFlow<BluetoothStatus> = statusRepository.bluetooth()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), statusRepository.currentBluetooth())

    private val _mediaTab = MutableStateFlow(MediaTab.LIVE)
    val mediaTab: StateFlow<MediaTab> = _mediaTab.asStateFlow()

    private val _service = MutableStateFlow<StreamingService?>(null)
    val service: StateFlow<StreamingService?> = _service.asStateFlow()

    /** Launcher je na ekranu (vodic se osvezava samo tada). */
    private val visible = MutableStateFlow(true)

    /** Povecava se na svaki povratak u launcher (onResume) da se feed osvezi. */
    private val refresh = MutableStateFlow(0)

    private val feedSettings = settings
        .map { listOf(it.feedWatchNext, it.feedExcluded, it.searchExcluded, it.youtubeApp) }
        .distinctUntilChanged()

    private val feedCache = FeedCache(app)

    /** Feed svakog taba drzi se u memoriji (i na disku): promena taba je trenutna, bez ucitavanja. */
    private val feeds = MutableStateFlow<Map<String, MediaFeed>>(emptyMap())
    val mediaFeed: StateFlow<MediaFeed> = combine(_mediaTab, _service, feeds) { tab, service, map -> map[feedKey(tab, service)] ?: MediaFeed(loading = true) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, MediaFeed(loading = true))
    private var lastRefresh = 0L

    private val _musicFeed = MutableStateFlow(MusicFeed())
    val musicFeed: StateFlow<MusicFeed> = _musicFeed.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    /** Rezultati + upit za koji su ZAVRSENI (dok se razlikuje od trenutnog upita, pretraga traje). */
    /** true = pretraga muzike sa telefona (radio + muzicke aplikacije). */
    private val _searchMusic = MutableStateFlow(false)
    /** Sta se trazi (tabovi iznad rezultata); ALL = upit sa telefona. */
    private val _searchKind = MutableStateFlow(com.maverick.launcher.data.SearchKind.MOVIES)
    val searchKind: StateFlow<com.maverick.launcher.data.SearchKind> = _searchKind.asStateFlow()
    private data class SearchReq(val query: String, val kind: com.maverick.launcher.data.SearchKind, val music: Boolean)
    private data class SearchDone(val req: SearchReq?, val results: List<SearchResult>)
    private val searchReq = combine(_searchQuery, _searchKind, _searchMusic) { q, k, m -> SearchReq(q, k, m) }
    private val searchState: StateFlow<SearchDone> = combine(searchReq.debounce(250), installed) { r, inst -> r to inst }
        .flatMapLatest { (r, inst) ->
            val source = if (r.music) kotlinx.coroutines.flow.flow { emit(contentRepository.searchMusic(r.query, settings.value, inst)) }
            else contentRepository.searchFlow(r.kind, r.query, settings.value, inst)
            source.map { SearchDone(r, it) }
                .onCompletion { if (it == null) emit(SearchDone(r, DONE)) }
                .catch { e -> com.maverick.launcher.data.DebugLog.log("search", "'${r.kind}' failed", e); emit(SearchDone(r, DONE)) }
        }
        // Kraj pretrage bez ijednog rezultata mora da se vidi kao "nema rezultata"; inace ostaje poslednje stanje.
        .scan(SearchDone(null, emptyList())) { prev, now -> if (now.results !== DONE) now else if (prev.req == now.req) prev else SearchDone(now.req, emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchDone(null, emptyList()))

    fun pickSearchKind(kind: com.maverick.launcher.data.SearchKind) { _searchMusic.value = false; _searchKind.value = kind }

    private val _searchGo = MutableStateFlow(0)
    val searchGo: StateFlow<Int> = _searchGo.asStateFlow()

    val searchResults: StateFlow<List<SearchResult>> = combine(searchState, _searchKind) { st, kind ->
        // Posle promene taba stari rezultati (npr. filmovi) ne ostaju pod novim.
        if (st.req?.kind != kind) emptyList() else st.results
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val searching: StateFlow<Boolean> = combine(searchReq, searchState) { r, done -> r.query.trim().length >= 2 && r != done.req }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _sources = MutableStateFlow(ContentSources())
    val sources: StateFlow<ContentSources> = _sources.asStateFlow()

    private val _iconPacks = MutableStateFlow<List<IconPack>>(emptyList())
    val iconPacks: StateFlow<List<IconPack>> = _iconPacks.asStateFlow()

    private val _system = MutableStateFlow(SystemState())
    val system: StateFlow<SystemState> = _system.asStateFlow()

    val profiles: StateFlow<List<Profile>> = settingsRepository.profiles
    val activeProfileId: StateFlow<String> = settingsRepository.activeId
    val device: StateFlow<DeviceState> = settingsRepository.device

    val battery: StateFlow<BatteryStatus> = statusRepository.battery()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BatteryStatus())

    private val _pinRequest = MutableStateFlow<PinRequest?>(null)
    val pinRequest: StateFlow<PinRequest?> = _pinRequest.asStateFlow()

    private val _appPicker = MutableStateFlow<AppPickerRequest?>(null)
    val appPicker: StateFlow<AppPickerRequest?> = _appPicker.asStateFlow()

    private val _iconPicker = MutableStateFlow<IconPicker?>(null)
    val iconPicker: StateFlow<IconPicker?> = _iconPicker.asStateFlow()

    private fun putFeed(key: String, feed: MediaFeed) = feeds.update { it + (key to feed) }

    // ---------- TV uzivo ----------

    val live = com.maverick.launcher.data.LiveTvSource(app)
    private val _favoriteChannels = MutableStateFlow(live.favorites())
    val favoriteChannels: StateFlow<Set<String>> = _favoriteChannels.asStateFlow()

    /** TV aplikacija: izbor iz Podesavanja, inace EON ako je instaliran. */
    fun tvPackage(): String? = settings.value.tvApp?.takeIf { p -> _apps.value.any { it.packageName == p } }
        ?: _apps.value.firstOrNull { it.packageName in com.maverick.launcher.data.Providers.EON.packageNames }?.packageName

    /** Izbor profila u TV aplikaciji (samo EON ga ima). */
    val tvProfiles = com.maverick.launcher.data.TvProfiles(app)
    fun tvHasProfiles(pkg: String?) = pkg in com.maverick.launcher.data.Providers.EON.packageNames

    private suspend fun updateLive() {
        val tv = tvPackage()?.let { p -> com.maverick.launcher.data.Providers.forPackage(p, _apps.value.find { it.packageName == p }?.label) }
        putFeed(MediaTab.LIVE.name, withContext(Dispatchers.Default) { live.feed(tv) })
    }

    fun channelWatched(item: ContentItem) {
        item.channelId?.let(live::markWatched)
    }

    fun onHidden() { visible.value = false }

    // ---------- Servisi (Netflix, Prime...) i Moja lista ----------

    private val serviceLoadedAt = HashMap<String, Long>()

    fun selectService(service: StreamingService?) {
        _service.value = service
        loadService()
    }

    private fun loadService() {
        val service = _service.value ?: return
        val tab = _mediaTab.value
        if (tab != MediaTab.MOVIES && tab != MediaTab.SERIES) return
        val key = feedKey(tab, service)
        if (System.currentTimeMillis() - (serviceLoadedAt[key] ?: 0L) < 30 * 60_000L) return
        serviceLoadedAt[key] = System.currentTimeMillis()
        viewModelScope.launch {
            if (key !in feeds.value) feedCache.loadMedia(key)?.let { putFeed(key, it) }
            val inst = _apps.value.associate { it.packageName to it.label }
            runCatching { contentRepository.serviceFeed(tab, service, settings.value, inst) }
                .onSuccess { f ->
                    if (f.popular.isNotEmpty()) { putFeed(key, f); feedCache.saveMedia(key, f) } else if (key !in feeds.value) putFeed(key, f)
                }
                .onFailure { e ->
                    com.maverick.launcher.data.DebugLog.log("service", "$key failed", e)
                    serviceLoadedAt.remove(key)
                    if (key !in feeds.value) putFeed(key, MediaFeed())
                }
        }
    }

    /** Glumci, rezija... po IMDb id-u, za info panel; trazi se tek kad fokus ostane na naslovu. */
    private val _details = MutableStateFlow<Map<String, com.maverick.launcher.data.CinemetaSource.Meta>>(emptyMap())
    val details: StateFlow<Map<String, com.maverick.launcher.data.CinemetaSource.Meta>> = _details.asStateFlow()

    private val _videos = MutableStateFlow<Map<String, com.maverick.launcher.data.YoutubeSource.Video>>(emptyMap())
    val videos: StateFlow<Map<String, com.maverick.launcher.data.YoutubeSource.Video>> = _videos.asStateFlow()

    private fun loadVideo(item: ContentItem) {
        val id = com.maverick.launcher.data.YoutubeSource.videoId(item) ?: return
        if (id in _videos.value) return
        viewModelScope.launch {
            runCatching { contentRepository.video(id, settings.value.language) }
                .onFailure { com.maverick.launcher.data.DebugLog.log("youtube", "details $id: ${it.message}") }
                .getOrNull()?.let { v -> _videos.update { (if (it.size > 200) emptyMap() else it) + (id to v) } }
        }
    }

    fun loadDetails(item: ContentItem) {
        if (item.type == com.maverick.launcher.data.ContentType.VIDEO) return loadVideo(item)
        val id = item.imdbId ?: return
        if (id in _details.value) return
        viewModelScope.launch {
            runCatching { contentRepository.details(item) }.getOrNull()?.let { m -> _details.update { (if (it.size > 200) emptyMap() else it) + (id to m) } }
        }
    }

    private val _myList = MutableStateFlow<List<ContentItem>>(emptyList())
    val myList: StateFlow<List<ContentItem>> = _myList.asStateFlow()

    fun toggleList(item: ContentItem) {
        if (item.channelId != null) {
            live.toggleFavorite(item.channelId)
            _favoriteChannels.value = live.favorites()
            viewModelScope.launch { updateLive() }
            return
        }
        val list = _myList.value
        _myList.value = if (list.any { it.id == item.id }) list.filter { it.id != item.id } else listOf(item.copy(isNew = false, isPopular = false)) + list
        viewModelScope.launch { feedCache.saveMyList(_myList.value) }
    }

    // ---------- Prozor sa dodacima i linkovima ----------

    private val stremio = com.maverick.launcher.data.StremioSource(app)
    /** Broj dodataka procitanih iz Stremio aplikacije (null = jos nije procitano). */
    private val _stremioAddons = MutableStateFlow(stremio.knownAddons)
    val stremioAddons: StateFlow<Int?> = _stremioAddons.asStateFlow()
    private val _streams = MutableStateFlow<StreamWindow?>(null)
    val streams: StateFlow<StreamWindow?> = _streams.asStateFlow()
    private var streamJob: Job? = null
    private var linkJob: Job? = null

    /** Film / serija: odmah prozor; dodaci, epizode i linkovi prvog dodatka stizu sami. */
    fun openStreams(item: ContentItem) {
        streamJob?.cancel()
        linkJob?.cancel()
        _dockVisible.value = false
        val series = item.type == com.maverick.launcher.data.ContentType.SERIES
        _streams.value = StreamWindow(item, loadingAddons = true, loadingEpisodes = series)
        streamJob = viewModelScope.launch {
            launch { stremio.warm() }
            if (series) launch { loadEpisodes(item) }
            loadAddons(item)
        }
    }

    private suspend fun loadEpisodes(item: ContentItem) {
        val list = runCatching { stremio.episodes(item.imdbId.orEmpty()) }.getOrDefault(emptyList())
        // "S04E03" iz Nastavi da gledas: ta epizoda je vec izabrana.
        val at = Regex("S(\\d+)\\s?:?E(\\d+)", RegexOption.IGNORE_CASE).find(item.subtitle.orEmpty())?.groupValues
        val start = at?.let { g -> list.find { it.season == g[1].toInt() && it.number == g[2].toInt() } } ?: list.firstOrNull()
        editStreams { it.copy(episodes = list, loadingEpisodes = false, season = start?.season ?: 1, episode = start) }
        loadLinks(0)
    }

    private suspend fun loadAddons(item: ContentItem) {
        val type = streamType(item)
        val all = runCatching { stremio.addons() }
        _stremioAddons.value = stremio.knownAddons
        editStreams { w ->
            w.copy(loadingAddons = false, unreadable = all.isFailure, addons = all.getOrDefault(emptyList()).filter { it.supports(type, item.imdbId.orEmpty()) })
        }
        loadLinks(0)
    }

    /** Podesavanja: procitaj ponovo dodatke iz Stremio aplikacije. */
    fun refreshStremio() {
        viewModelScope.launch {
            runCatching { stremio.addons() }
            _stremioAddons.value = stremio.knownAddons
        }
    }

    /** Detalji naslova u samom Stremiju, kad spisak dodataka ne moze da se procita. */
    fun stremioDetails(): String? {
        val w = _streams.value ?: return null
        val item = w.item ?: return null
        return com.maverick.launcher.data.StremioSource.detailUri(streamType(item), item.imdbId ?: return null, videoId(w) ?: item.imdbId)
    }

    fun closeStreams() {
        _streams.value = null
        streamJob?.cancel()
        linkJob?.cancel()
    }

    /** Izbor u prozoru sa linkovima sa telefona; vraca link koji treba pustiti. Redni brojevi su iz `ST`. */
    fun remoteLink(a: com.maverick.launcher.remote.RemoteAction.Link): com.maverick.launcher.data.StreamLink? {
        val w = _streams.value ?: return null
        val arg = a.args.firstOrNull().orEmpty()
        when (a.command) {
            'S' -> arg.toIntOrNull()?.let(::pickSeason)
            'E' -> w.episodes.firstOrNull { it.id == arg }?.let(::pickEpisode)
            'X' -> closeStreams()
            'A' -> arg.toIntOrNull()?.let(w.addons::getOrNull)?.let(::pickAddon)
            'P' -> {
                val addon = arg.toIntOrNull()?.let(w.addons::getOrNull) ?: return null
                val link = a.args.getOrNull(1)?.toIntOrNull()?.let { w.links[addon.url]?.getOrNull(it) } ?: return null
                pickAddon(addon)
                return link
            }
        }
        return null
    }

    private fun editStreams(change: (StreamWindow) -> StreamWindow) = _streams.update { it?.let(change) }

    fun pickSeason(season: Int) {
        val first = _streams.value?.episodes?.firstOrNull { it.season == season } ?: return
        pickEpisode(first)
    }

    fun pickEpisode(episode: com.maverick.launcher.data.Episode) {
        if (_streams.value?.episode == episode) return
        editStreams { it.copy(episode = episode, season = episode.season, addon = null, links = emptyMap(), errors = emptySet()) }
        loadLinks(250)
    }

    fun pickAddon(addon: com.maverick.launcher.data.StreamAddon) = editStreams { it.copy(addon = addon) }

    private fun streamType(item: ContentItem) = if (item.type == com.maverick.launcher.data.ContentType.SERIES) "series" else "movie"

    private fun videoId(w: StreamWindow): String? = if (w.item?.type == com.maverick.launcher.data.ContentType.SERIES) w.episode?.id else w.item?.imdbId

    /**
     * Pita SVE dodatke istovremeno; u prozoru se pojavljuju samo oni koji imaju linkove (prazni ostaju sakriveni).
     * Prvi koji stigne je izabran. [wait] = kratka pauza da brzo prelazenje preko epizoda ne salje zahteve.
     */
    private fun loadLinks(wait: Long) {
        linkJob?.cancel()
        val w = _streams.value ?: return
        val item = w.item ?: return
        val id = videoId(w) ?: return
        linkJob = viewModelScope.launch {
            delay(wait)
            w.addons.filter { it.url !in w.links }.forEach { addon ->
                launch {
                    val links = runCatching { stremio.streams(addon, streamType(item), id) }
                        .onFailure { if (it !is kotlinx.coroutines.CancellationException) com.maverick.launcher.data.DebugLog.log("streams", "${addon.name} failed", it) }
                    if (!isActive) return@launch
                    // Odgovor za epizodu koja vise nije izabrana se odbacuje.
                    editStreams { now ->
                        when {
                            videoId(now) != id -> now
                            links.isSuccess -> {
                                val l = links.getOrThrow()
                                now.copy(links = now.links + (addon.url to l), addon = now.addon ?: addon.takeIf { l.isNotEmpty() })
                            }
                            else -> now.copy(errors = now.errors + addon.url)
                        }
                    }
                }
            }
        }
    }

    /** Adresa Stremio plejera za izabrani link, i rezervna (detalji naslova). */
    fun playerUris(link: com.maverick.launcher.data.StreamLink): Pair<String, String>? {
        val w = _streams.value ?: return null
        val item = w.item ?: return null
        val addon = w.addon ?: return null
        val meta = item.imdbId ?: return null
        val video = videoId(w) ?: return null
        val type = streamType(item)
        return com.maverick.launcher.data.StremioSource.playerUri(link, addon, type, meta, video) to
            com.maverick.launcher.data.StremioSource.detailUri(type, meta, video)
    }

    init {
        viewModelScope.launch {
            while (true) {
                val ok = runCatching { _weather.value = weatherRepository.fetch() }.isSuccess
                delay(if (ok) 30 * 60_000L else 2 * 60_000L)
            }
        }
        // 1) Odmah: poslednji feed sa diska.
        viewModelScope.launch {
            (MediaTab.entries - MediaTab.LIVE).forEach { tab ->
                feedCache.loadMedia(tab.name)?.let { f -> if (tab.name !in feeds.value) putFeed(tab.name, f) }
            }
            _myList.value = feedCache.loadMyList()
            feedCache.loadMusic()?.let { if (_musicFeed.value == MusicFeed()) _musicFeed.value = it.withoutVideo() }
        }
        // 2) U pozadini: sveze podaci za SVE tabove (trenutni prvi), pa originali (TVmaze/Wikidata).
        viewModelScope.launch {
            combine(feedSettings, installed.filter { it.isNotEmpty() }, refresh) { _, inst, _ -> inst }
                .debounce(300)
                .collectLatest { inst -> refreshAll(inst) }
        }
        // TV uzivo: vodic sa diska / interneta, a police se prave ponovo svakog minuta dok se launcher vidi.
        viewModelScope.launch {
            combine(visible, settings.map { it.tvApp }.distinctUntilChanged(), installed) { v, _, _ -> v }.collectLatest { shown ->
                while (shown) {
                    if (live.guide != null) updateLive()
                    if (live.refresh() || live.guide != null) updateLive() else putFeed(MediaTab.LIVE.name, MediaFeed())
                    delay(60_000L - System.currentTimeMillis() % 60_000L + 200L)
                }
            }
        }
        // Vodic se obnavlja i dok se gleda nesto drugo, da pri povratku nikad ne mora da se ceka.
        viewModelScope.launch {
            while (true) {
                delay(30 * 60_000L)
                runCatching { live.refresh() }
            }
        }
        viewModelScope.launch {
            settings.map { it.iconPack to it.customIcons }.distinctUntilChanged().collect { loadApps() }
        }
    }

    private suspend fun refreshAll(inst: Map<String, String>) {
        lastRefresh = System.currentTimeMillis()
        contentRepository.invalidate()
        val s = settings.value
        val order = (listOf(_mediaTab.value) + (MediaTab.entries - _mediaTab.value)) - MediaTab.LIVE
        val fresh = HashMap<MediaTab, MediaFeed>()
        for (tab in order) {
            val f = runCatching { contentRepository.feed(tab, s, inst) }.getOrNull() ?: continue
            val empty = f.new.isEmpty() && f.popular.isEmpty() && f.continueWatching.isEmpty() && f.channels.isEmpty()
            // Bez interneta ostaje prikazan poslednji sacuvani feed.
            if (empty && feeds.value[tab.name]?.let { !it.loading } == true) continue
            fresh[tab] = f
            putFeed(tab.name, f)
        }
        runCatching { contentRepository.music(s, inst) }.getOrNull()?.let { withHistory(it) }?.let {
            _musicFeed.value = it
            feedCache.saveMusic(it)
        }
        _sources.value = runCatching { contentRepository.sources(inst) }.getOrDefault(_sources.value)
        for ((tab, f) in fresh) {
            val resolved = runCatching { contentRepository.resolveOrigins(f) }.getOrDefault(f)
            if (resolved !== f) putFeed(tab.name, resolved)
            feedCache.saveMedia(tab.name, resolved)
        }
        prepareServices(s, inst)
    }

    /** Servisi (Netflix, Prime...) koji jos nikad nisu otvoreni: sadrzaj se pripremi na disku, pa se i prvi put otvaraju odmah. */
    private suspend fun prepareServices(s: LauncherSettings, inst: Map<String, String>) {
        for (tab in listOf(MediaTab.MOVIES, MediaTab.SERIES)) for (service in StreamingService.entries) {
            val key = feedKey(tab, service)
            if (key in feeds.value || feedCache.has(key)) continue
            val f = runCatching { contentRepository.serviceFeed(tab, service, s, inst) }.getOrNull() ?: continue
            if (f.popular.isNotEmpty()) feedCache.saveMedia(key, f)
        }
    }

    private suspend fun loadApps() {
        _apps.value = appRepository.loadApps(settings.value.iconPack, settings.value.customIcons)
    }

    /** Pri svakom povratku u launcher: aplikacije, stanje sistema, sadrzaj. */
    /** Lista aplikacija (ikonice, baneri) se ucitava samo kad se paketi promene, ne na svaki povratak. */
    @Volatile private var appsDirty = true
    private val packageReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: android.content.Intent) {
            appsDirty = true
            viewModelScope.launch { reloadAppsIfDirty() }
        }
    }

    init {
        val filter = android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_PACKAGE_ADDED)
            addAction(android.content.Intent.ACTION_PACKAGE_REMOVED)
            addAction(android.content.Intent.ACTION_PACKAGE_CHANGED)
            addAction(android.content.Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        androidx.core.content.ContextCompat.registerReceiver(app, packageReceiver, filter, androidx.core.content.ContextCompat.RECEIVER_EXPORTED)
    }

    override fun onCleared() {
        runCatching { app.unregisterReceiver(packageReceiver) }
        super.onCleared()
    }

    private suspend fun reloadAppsIfDirty() {
        if (!appsDirty) return
        appsDirty = false
        loadApps()
        _iconPacks.value = runCatching { iconPackRepository.installedPacks() }.getOrDefault(emptyList())
    }

    // ---------- Blaga automatska optimizacija ----------
    private var lastAutoClean = 0L

    /**
     * Kad je memorija tesna, a korisnik je na pocetnom ekranu: `am kill` (sistem gasi samo kesirane
     * pozadinske procese koje bi ionako mogao da ugasi). Bez force-stop-a, najvise jednom u 30 min.
     */
    private fun maybeAutoOptimize() {
        if (!settings.value.autoOptimize) return
        val now = System.currentTimeMillis()
        if (now - lastAutoClean < 30 * 60_000L) return
        viewModelScope.launch(Dispatchers.IO) {
            delay(4_000) // da ne smeta animaciji povratka na pocetni ekran
            if (!cleaner.memoryTight()) return@launch
            lastAutoClean = System.currentTimeMillis()
            runCatching { cleaner.gentle() }
        }
    }

    fun onResume() {
        visible.value = true
        maybeAutoOptimize()
        viewModelScope.launch {
            reloadAppsIfDirty()
            snapshotPreviousHome()
            refreshSystem()
            // Feed se osvezava najvise na 3 minuta (povratak iz aplikacije ne pokrece uvek mrezu).
            if (System.currentTimeMillis() - lastRefresh > 3 * 60_000L) refresh.value++
            checkUpdate()
        }
    }

    private val dockOnDemand get() = settings.value.dock.mode == DockMode.ON_DEMAND && !_screen.value.noDock

    /**
     * Home: ako launcher nije bio na ekranu -> pocetni ekran (TV / Filmovi / Serije / Tube).
     * Ako jeste: prozor sa linkovima ili dock -> zatvori; pod-ekran -> pocetni; pocetni -> otvori dock (levo).
     */
    fun onHomePressed(alreadyOnHome: Boolean) {
        when {
            // Povratak iz filma: prozor sa linkovima je vec zatvoren, ostaje ista kartica.
            !alreadyOnHome -> { closeStreams(); _screen.value = Screen.MEDIA; _dockVisible.value = false }
            _streams.value != null -> closeStreams()
            _dockVisible.value -> _dockVisible.value = false
            _screen.value != Screen.MEDIA -> _screen.value = Screen.MEDIA
            dockOnDemand -> _dockVisible.value = true
        }
    }

    fun openDock() { if (dockOnDemand && _streams.value == null) _dockVisible.value = true }

    fun toggleDock() { if (dockOnDemand && _streams.value == null) _dockVisible.value = !_dockVisible.value }

    fun closeDock() { _dockVisible.value = false }

    /** Pretraga sa telefona: ekran Pretraga na istom tabu (filmovi / serije / Tube). */
    fun remoteSearch(req: com.maverick.launcher.remote.RemoteSearch) {
        // Novo trazenje sklanja prozor sa linkovima; isti upit (povratak na telefonu) ga ne dira.
        if (_streams.value != null && (req.query != _searchQuery.value || req.kind != _searchKind.value)) closeStreams()
        pickSearchKind(req.kind)
        _searchMusic.value = req.music
        _searchQuery.value = req.query
        if (_screen.value != Screen.SEARCH) { _screen.value = Screen.SEARCH; _dockVisible.value = false }
        if (req.go) _searchGo.value++
    }

    private val _musicJump = MutableStateFlow<Pair<String, Int>?>(null)
    val musicJump: StateFlow<Pair<String, Int>?> = _musicJump.asStateFlow()

    /** Sa telefona: sekcija na izabranom tabu. */
    fun remoteMediaTab(tab: MediaTab, service: String? = null) {
        closeStreams()
        selectMediaTab(tab)
        // Bez oznake ostaje servis koji je vec izabran; "all" (ili nepoznat) = sve.
        if (service != null) selectService(StreamingService.of(service))
        openScreen(Screen.MEDIA)
    }

    /** Sa telefona: ekran Muzika (ako ima sadrzaja) i fokus na sekciju. */
    fun remoteMusicJump(section: String) {
        val f = musicFeed.value
        if (f.nowPlaying == null && f.recent.isEmpty() && f.playlists.isEmpty() && f.genres.isEmpty()) return
        if (_screen.value != Screen.MUSIC) openScreen(Screen.MUSIC)
        _musicJump.value = section to ((_musicJump.value?.second ?: 0) + 1)
    }

    /** Radio iz pretrage: svira u launcheru, ide na vrh istorije u Muzici, ekran Muzika. */
    fun playRadio(item: com.maverick.launcher.data.ContentItem) {
        com.maverick.launcher.data.RadioPlayer.play(app, item)
        val f = _musicFeed.value
        val played = (listOf(item) + listOfNotNull(f.nowPlaying) + f.recent).distinctBy { it.id }
        _musicFeed.value = f.copy(nowPlaying = played.first(), recent = played.drop(1))
        viewModelScope.launch { feedCache.saveMusicHistory((played + feedCache.loadMusicHistory()).distinctBy { it.id }.take(1 + com.maverick.launcher.data.MUSIC_HISTORY_MAX)) }
        openScreen(Screen.MUSIC)
    }

    fun openScreen(screen: Screen) {
        // Pretraga krece od onoga sto se gleda: Serije -> serije, Tube -> snimci, inace filmovi.
        if (screen == Screen.SEARCH) pickSearchKind(
            when (_mediaTab.value) {
                MediaTab.SERIES -> com.maverick.launcher.data.SearchKind.SERIES
                MediaTab.YOUTUBE -> com.maverick.launcher.data.SearchKind.TUBE
                else -> com.maverick.launcher.data.SearchKind.MOVIES
            },
        )
        _screen.value = screen
        _dockVisible.value = false
    }

    /** Back / Esc: zatvori dock, inace idi jedan nivo gore. Na pocetnom ne radi nista. */
    fun onBack() {
        when {
            _streams.value != null -> closeStreams()
            _dockVisible.value -> _dockVisible.value = false
            else -> _screen.value.parent?.let { _screen.value = it }
        }
    }

    fun selectMediaTab(tab: MediaTab) {
        _mediaTab.value = tab
        loadService()
    }

    fun search(query: String) { _searchQuery.value = query }

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) {
        settingsRepository.update(transform)
        if (!dockOnDemand) _dockVisible.value = false
    }

    private val _systemAction = MutableStateFlow(SystemActionState())
    val systemAction: StateFlow<SystemActionState> = _systemAction.asStateFlow()

    private fun refreshSystem() {
        _system.value = LauncherSystem.state(app, tvProvider.hasPermission(), device.value.previousHome, adb.available)
    }

    /** Zapamti trenutni (ne-Maverick) launcher i servise pristupacnosti, da bi "Vrati" znao sta da vrati. */
    private fun snapshotPreviousHome() {
        val current = LauncherSystem.defaultHome(app) ?: return
        if (current == app.packageName) return
        val access = LauncherSystem.accessibilityServices(app).split(':')
            .filter { it.isNotBlank() && !it.startsWith(app.packageName + "/") }.joinToString(":")
        if (current != device.value.previousHome || access != device.value.previousAccessibility) {
            settingsRepository.updateDevice { it.copy(previousHome = current, previousAccessibility = access) }
        }
    }

    private fun runSystem(action: suspend () -> String) {
        if (_systemAction.value.busy) return
        _systemAction.value = SystemActionState(busy = true)
        viewModelScope.launch {
            // Nikad beskonacno "radi se" (npr. TV ceka potvrdu debuga koju niko ne vidi): posle 90 s greska.
            _systemAction.value = runCatching { kotlinx.coroutines.withTimeout(90_000) { action() } }.fold(
                onSuccess = { com.maverick.launcher.data.DebugLog.log("setup", "result: $it"); SystemActionState(message = it) },
                onFailure = {
                    com.maverick.launcher.data.DebugLog.log("setup", "failed: ${it.message}", it)
                    SystemActionState(message = it.message ?: it.javaClass.simpleName, error = true)
                },
            )
            refreshSystem()
            delay(1500)
            refreshSystem()
        }
    }

    fun checkAdb(okText: String, msg: SetupStrings) = runSystem {
        try {
            adb.shell("echo ok")
        } catch (e: com.maverick.launcher.data.AdbOffException) {
            throw IllegalStateException(msg.adbOff)
        }
        refresh.value++
        okText
    }

    /** Radi li ADB (brzo: ako je mrezni debug iskljucen, odmah false). */
    private suspend fun adbWorks(): Boolean = runCatching { adb.shell("echo ok") }.isSuccess

    private fun openSettingsScreen(intent: Intent): Boolean = runCatching {
        app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    /** Ukljuci nas servis za Home dugme (preko ADB-a) i presretanje Home-a. */
    private suspend fun enableHomeService() {
        settingsRepository.update { it.copy(overrideHome = true) }
        val ours = "${app.packageName}/${com.maverick.launcher.service.HomeButtonService::class.java.name}"
        val current = LauncherSystem.accessibilityServices(app)
        if (current.split(':').none { it.startsWith(app.packageName + "/") }) {
            val wanted = (current.split(':').filter { it.isNotBlank() } + ours).joinToString(":")
            adb.shell("settings put secure enabled_accessibility_services '$wanted'")
        }
        adb.shell("settings put secure accessibility_enabled 1")
    }

    /**
     * Maverick kao glavni launcher, sve jednim pritiskom. Sa ADB-om: uloga HOME (pa set-home-activity), servis za
     * Home dugme, gase se servisi drugih launchera i fabricki launcher. Ako TV ne da ulogu, ostaje servis za Home.
     * Bez ADB-a: sistemski zahtev za ulogu ([askRole], mora "for result"), inace podesavanja pristupacnosti.
     */
    fun makeDefault(okText: String, msg: SetupStrings, askRole: () -> Boolean) = runSystem {
        com.maverick.launcher.data.DebugLog.log("setup", "make default: current home=${LauncherSystem.defaultHome(app)}")
        snapshotPreviousHome()
        if (adbWorks()) {
            if (!LauncherSystem.isDefault(app)) {
                runCatching { adb.shell("cmd role add-role-holder --user 0 android.app.role.HOME ${app.packageName}") }
                delay(400)
            }
            if (!LauncherSystem.isDefault(app)) {
                runCatching { adb.shell("cmd package set-home-activity --user 0 ${app.packageName}/com.maverick.launcher.MainActivity") }
                delay(400)
            }
            enableHomeService()
            if (!LauncherSystem.isDefault(app)) {
                com.maverick.launcher.data.DebugLog.log("setup", "role + set-home-activity refused, home=${LauncherSystem.defaultHome(app)}")
                return@runSystem msg.homeByService
            }
            stopOtherServices()
            disableStock()
            return@runSystem okText
        }
        if (LauncherSystem.isDefault(app)) return@runSystem homeServiceByHand(msg)
        com.maverick.launcher.data.DebugLog.log("setup", "no ADB: asking the system for the HOME role")
        if (askRole()) return@runSystem msg.homeAsk
        homeRoleRefused(msg)
    }

    /** Ukljuci / iskljuci servis za Home dugme. Bez ADB-a ga korisnik menja u podesavanjima pristupacnosti. */
    fun setHomeService(enabled: Boolean, okText: String, msg: SetupStrings) = runSystem {
        if (!adbWorks()) return@runSystem homeServiceByHand(msg)
        if (enabled) enableHomeService() else {
            settingsRepository.update { it.copy(overrideHome = false) }
            val kept = LauncherSystem.accessibilityServices(app).split(':')
                .filter { it.isNotBlank() && !it.startsWith(app.packageName + "/") }.joinToString(":")
            adb.shell("settings put secure enabled_accessibility_services '$kept'")
            if (kept.isEmpty()) adb.shell("settings put secure accessibility_enabled 0")
        }
        okText
    }

    private fun homeServiceByHand(msg: SetupStrings): String {
        settingsRepository.update { it.copy(overrideHome = true) }
        openSettingsScreen(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        return msg.homeServiceToggle
    }

    /** Sistem nije dao ulogu HOME (ili je nema): Home dugme preko naseg servisa, korisnik ga ukljucuje rucno. */
    private fun homeRoleRefused(msg: SetupStrings): String {
        if (LauncherSystem.isDefault(app)) return msg.alreadyOn
        settingsRepository.update { it.copy(overrideHome = true) }
        if (LauncherSystem.isAccessibilityEnabled(app)) return msg.homeByService
        openSettingsScreen(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        throw IllegalStateException(msg.homeServiceManual)
    }

    /** Ponuda za pocetni ekran se prikazuje samo jednom. */
    fun dismissHomeSetup() = settingsRepository.updateDevice { it.copy(setupPromptShown = true) }

    /** Odgovor na sistemski zahtev za ulogu HOME (MainActivity, onActivityResult). */
    fun onHomeRoleResult(okText: String, msg: SetupStrings) = runSystem {
        delay(300)
        com.maverick.launcher.data.DebugLog.log("setup", "HOME role answer: default=${LauncherSystem.isDefault(app)}, home=${LauncherSystem.defaultHome(app)}")
        if (LauncherSystem.isDefault(app)) okText else homeRoleRefused(msg)
    }

    /** Pokreni / Ukloni sistemski (fabricki) launcher. Gasi se sa disable-user, pa podaci ostaju. Bez ADB-a: info o aplikaciji. */
    fun setStockLauncher(enabled: Boolean, okText: String, msg: SetupStrings) = runSystem {
        val stock = LauncherSystem.stockLaunchers(app)
        if (stock.isEmpty()) return@runSystem okText
        val targets = if (enabled) {
            stock.filter { !it.enabled && it.packageName in device.value.disabledByUs }.map { it.packageName }
                .ifEmpty { stock.filter { !it.enabled }.map { it.packageName }.take(1) }
        } else stock.filter { it.enabled && !it.guarded }.map { it.packageName }
        val healGuarded = !enabled && stock.any { it.guarded && !it.enabled }
        if (targets.isEmpty() && !healGuarded) return@runSystem if (enabled) msg.alreadyOn else msg.alreadyOff
        if (!adbWorks()) {
            targets.firstOrNull()?.let { pkg ->
                openSettingsScreen(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg")))
            }
            throw IllegalStateException("${msg.adbOff} ${msg.stockManual}")
        }
        if (enabled) {
            targets.forEach { adb.shell("pm enable $it") }
            settingsRepository.updateDevice { it.copy(disabledByUs = it.disabledByUs - targets.toSet()) }
        } else {
            snapshotPreviousHome()
            disableStock()
        }
        okText
    }

    /** Guarded launchers stay on (and are healed if an older version turned them off). */
    private suspend fun disableStock() {
        val stock = LauncherSystem.stockLaunchers(app)
        stock.filter { it.guarded && !it.enabled }.forEach { adb.shell("pm enable ${it.packageName}") }
        val targets = stock.filter { it.enabled && !it.guarded }.map { it.packageName }
        targets.forEach { adb.shell("pm disable-user --user 0 $it") }
        if (targets.isNotEmpty()) settingsRepository.updateDevice { it.copy(disabledByUs = it.disabledByUs + targets) }
    }

    /**
     * Vrati prethodni launcher: ponovo ukljuci sistemske launchere koje je Maverick iskljucio,
     * vrati servise pristupacnosti, postavi prethodni launcher za podrazumevani i otvori ga.
     * Podesavanja Mavericka ostaju sacuvana. Bez ADB-a: iskljuci presretanje Home-a i otvori izbor launchera.
     */
    fun revertLauncher(okText: String, openHome: (String?) -> Unit) = runSystem {
        val s = device.value
        val target = LauncherSystem.restorableHome(app, s.previousHome)
        settingsRepository.update { it.copy(overrideHome = false) }
        try {
            (s.disabledByUs + listOfNotNull(target)).forEach { adb.shell("pm enable $it") }
            // Home first: LauncherGuard puts the other launcher's services back off while Maverick holds Home.
            target?.let { adb.shell("cmd role add-role-holder --user 0 android.app.role.HOME $it") }
            (s.revokedByUs + listOfNotNull(target)).forEach { runCatching { adb.shell("pm grant $it $WRITE_SECURE") } }
            val ours = app.packageName + "/"
            val current = LauncherSystem.accessibilityServices(app)
            val wanted = (current.split(':') + s.previousAccessibility.orEmpty().split(':'))
                .filter { it.isNotBlank() && !it.startsWith(ours) }.distinct().joinToString(":")
            if (wanted != current) {
                adb.shell("settings put secure enabled_accessibility_services '$wanted'")
                adb.shell("settings put secure accessibility_enabled ${if (wanted.isEmpty()) 0 else 1}")
            }
            settingsRepository.updateDevice { it.copy(disabledByUs = emptySet(), revokedByUs = emptySet()) }
            openHome(target)
            okText
        } catch (e: Exception) {
            openHome(null)
            throw e
        }
    }

    private val cleaner = com.maverick.launcher.data.SystemCleaner(app, adb) {
        val p = com.maverick.launcher.data.Providers
        (listOfNotNull(tvPackage(), settings.value.youtubeApp, settings.value.musicApp) + p.STREMIO.packageNames + p.SMARTTUBE.packageNames).toSet()
    }

    /** Optimizacija (ciscenje sistema); vraca rezultat za poruku. */
    suspend fun optimize() = cleaner.clean()

    // ---------- Traka: meni aplikacije ----------

    /** Trenutni redosled aplikacija u traci (prazno u podesavanjima = automatski izbor). */
    private fun dockApps(): List<String> = settings.value.dock.apps.ifEmpty {
        _apps.value.filter { it.banner != null }.ifEmpty { _apps.value }.take(5).map { it.packageName }
    }

    fun moveDockApp(pkg: String, delta: Int) {
        val list = dockApps().toMutableList()
        val i = list.indexOf(pkg)
        val j = i + delta
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i))
        updateSettings { it.copy(dock = it.dock.copy(apps = list)) }
    }

    fun removeFromDock(pkg: String) = updateSettings { it.copy(dock = it.dock.copy(apps = dockApps() - pkg)) }

    /** Ponudjene ikonice: originalna, baner (ako postoji) i iz svakog instaliranog icon pack-a. */
    fun openIconPicker(pkg: String, originalLabel: String, bannerLabel: String) {
        val app = _apps.value.find { it.packageName == pkg } ?: return
        viewModelScope.launch {
            val options = withContext(Dispatchers.IO) {
                val pm = this@LauncherViewModel.app.packageManager
                buildList {
                    runCatching { pm.getActivityIcon(app.launchIntent.component ?: return@runCatching null) }.getOrNull()
                        ?.let { add(IconOption(null, originalLabel, it.fitBitmap(144).asImageBitmap())) }
                    app.banner?.let { add(IconOption("banner", bannerLabel, it)) }
                    iconPackRepository.installedPacks().forEach { pack ->
                        iconPackRepository.iconFor(pack.packageName, pkg, app.activityName)?.let {
                            add(IconOption("pack:${pack.packageName}", pack.label, it.fitBitmap(144).asImageBitmap()))
                        }
                    }
                }
            }
            _iconPicker.value = IconPicker(pkg, app.label, options, settings.value.customIcons[pkg])
        }
    }

    fun setCustomIcon(pkg: String, key: String?) {
        updateSettings { s -> s.copy(customIcons = if (key == null) s.customIcons - pkg else s.customIcons + (pkg to key)) }
        _iconPicker.value = null
    }

    fun closeIconPicker() { _iconPicker.value = null }

    // ---------- TV i muzika: aplikacija po izboru ----------

    private fun installedApp(pkg: String?) = pkg?.let { p -> _apps.value.find { it.packageName == p } }

    /** Nijedna TV aplikacija nije izabrana (ni EON pronadjen): izbor, pa korisnik ponovo bira kanal. */
    fun pickTvApp() { _appPicker.value = AppPickerRequest(AppPickerKind.TV, launchAfter = false) }

    private val _musicSourcePicker = MutableStateFlow<com.maverick.launcher.ui.MusicSourcePicker?>(null)
    val musicSourcePicker: StateFlow<com.maverick.launcher.ui.MusicSourcePicker?> = _musicSourcePicker.asStateFlow()

    /** Izbor aplikacija za muzicki feed (prvi pritisak na Muziku ili Podesavanja -> Aplikacije). */
    fun pickMusicSources(openAfter: Boolean = false) {
        viewModelScope.launch {
            val inst = _apps.value.associate { it.packageName to it.label }
            val candidates = runCatching { contentRepository.musicCandidates(inst) }.getOrDefault(emptyList())
            val current = (settings.value.musicFeedApps ?: candidates.toSet()).filter { it in candidates }.toSet()
            _musicSourcePicker.value = com.maverick.launcher.ui.MusicSourcePicker(candidates, current, openAfter)
        }
    }

    fun toggleMusicSource(pkg: String) {
        _musicSourcePicker.value = _musicSourcePicker.value?.let { p ->
            p.copy(selected = if (pkg in p.selected) p.selected - pkg else p.selected + pkg)
        }
    }

    fun closeMusicSources() { _musicSourcePicker.value = null }

    fun confirmMusicSources(launch: (AppInfo) -> Unit) {
        val p = _musicSourcePicker.value ?: return
        _musicSourcePicker.value = null
        updateSettings { it.copy(musicFeedApps = p.selected) }
        viewModelScope.launch {
            val inst = _apps.value.associate { it.packageName to it.label }
            contentRepository.invalidate()
            runCatching { contentRepository.music(settings.value.copy(musicFeedApps = p.selected), inst) }.getOrNull()?.let { withHistory(it) }?.let {
                _musicFeed.value = it
                feedCache.saveMusic(it)
            }
            if (p.openAfter) openMusic(launch)
        }
    }

    /**
     * Istorija u Muzici: sveze stavke + ranije sacuvane (Watch Next obicno cuva samo poslednju po aplikaciji),
     * samo iz izabranih muzickih aplikacija; ako ih je i dalje manje od sada + [MUSIC_HISTORY_MIN],
     * dopuni iz zanrova pa plejlista.
     */
    private suspend fun withHistory(f: MusicFeed): MusicFeed {
        val chosen = settings.value.musicFeedApps
        val fresh = listOfNotNull(f.nowPlaying) + f.recent
        val saved = feedCache.loadMusicHistory().filter { chosen == null || it.launchPackage in chosen || it.isRadio() }
        val played = (fresh + saved).distinctBy { it.id }.take(1 + com.maverick.launcher.data.MUSIC_HISTORY_MAX)
        if (fresh.isNotEmpty()) feedCache.saveMusicHistory(played)
        val need = 1 + com.maverick.launcher.data.MUSIC_HISTORY_MIN - played.size
        val all = if (need <= 0) played
        else played + (f.genres + f.playlists).filter { c -> played.none { it.id == c.id } }.distinctBy { it.id }.take(need)
        return f.copy(nowPlaying = all.firstOrNull(), recent = all.drop(1)).withoutVideo()
    }

    /** Stari kes (pre razdvajanja) moze da sadrzi video servise; Muzika ih nikad ne prikazuje. */
    private fun MusicFeed.withoutVideo(): MusicFeed {
        fun ok(i: com.maverick.launcher.data.ContentItem) = com.maverick.launcher.data.Providers.VIDEO.none { p ->
            i.launchPackage in p.packageNames || i.source == p || i.origin == p
        }
        return copy(
            nowPlaying = nowPlaying?.takeIf(::ok),
            recent = recent.filter(::ok),
            playlists = playlists.filter(::ok),
            genres = genres.filter(::ok),
        )
    }

    /**
     * Mehur Muzika: prvi put se biraju aplikacije za feed; zatim ekran Muzika ako ima sadrzaja,
     * inace izabrana aplikacija za muziku (ili izbor).
     */
    fun openMusic(launch: (AppInfo) -> Unit) {
        if (settings.value.musicFeedApps == null) { pickMusicSources(openAfter = true); return }
        val f = musicFeed.value
        val hasFeed = f.nowPlaying != null || f.recent.isNotEmpty() || f.playlists.isNotEmpty() || f.genres.isNotEmpty()
        val app = installedApp(settings.value.musicApp)
        when {
            hasFeed -> openScreen(Screen.MUSIC)
            app != null -> launch(app)
            else -> _appPicker.value = AppPickerRequest(AppPickerKind.MUSIC, launchAfter = true)
        }
    }

    fun pickApp(kind: AppPickerKind) { _appPicker.value = AppPickerRequest(kind, launchAfter = false) }

    fun chooseApp(kind: AppPickerKind, pkg: String?, launch: (AppInfo) -> Unit) {
        val req = _appPicker.value
        _appPicker.value = null
        updateSettings {
            when (kind) {
                AppPickerKind.TV -> it.copy(tvApp = pkg, tvProfile = null)
                AppPickerKind.MUSIC -> it.copy(musicApp = pkg)
                AppPickerKind.YOUTUBE -> it.copy(youtubeApp = pkg)
            }
        }
        if (req?.launchAfter == true) installedApp(pkg)?.let(launch)
    }

    fun closeAppPicker() { _appPicker.value = null }

    // ---------- Profili ----------

    fun addProfile(name: String) = settingsRepository.addProfile(name)
    fun renameProfile(id: String, name: String) = settingsRepository.renameProfile(id, name)
    fun switchProfile(id: String) { settingsRepository.switchProfile(id); _dockVisible.value = false }
    fun deleteProfile(id: String) = settingsRepository.deleteProfile(id)

    // ---------- Zakljucavanje aplikacija (PIN) ----------

    private var pinSuccess: (() -> Unit)? = null
    private var firstNewPin: String? = null
    /** Posle uspesnog PIN-a u podesavanjima, izmene zakljucavanja ne traze PIN 5 minuta. */
    private var settingsUnlockedUntil = 0L

    fun isLocked(pkg: String?): Boolean = pkg != null && device.value.pinHash != null && pkg in device.value.lockedApps

    /** Ako je aplikacija zakljucana trazi PIN, pa tek onda [action]. */
    fun launchGuarded(pkg: String?, action: () -> Unit) {
        if (!isLocked(pkg)) return action()
        pinSuccess = action
        _pinRequest.value = PinRequest(PinMode.UNLOCK)
    }

    private fun settingsGuard(action: () -> Unit) {
        if (device.value.pinHash == null || System.currentTimeMillis() < settingsUnlockedUntil) return action()
        pinSuccess = { settingsUnlockedUntil = System.currentTimeMillis() + 5 * 60_000L; action() }
        _pinRequest.value = PinRequest(PinMode.UNLOCK)
    }

    fun submitPin(code: String, wrongText: String, mismatchText: String) {
        val req = _pinRequest.value ?: return
        when (req.mode) {
            PinMode.UNLOCK -> if (SettingsRepository.hashPin(code) == device.value.pinHash) {
                _pinRequest.value = null
                pinSuccess?.invoke().also { pinSuccess = null }
            } else {
                _pinRequest.value = req.copy(error = wrongText)
            }
            PinMode.NEW -> {
                firstNewPin = code
                _pinRequest.value = PinRequest(PinMode.CONFIRM)
            }
            PinMode.CONFIRM -> if (code == firstNewPin) {
                settingsRepository.updateDevice { it.copy(pinHash = SettingsRepository.hashPin(code)) }
                settingsUnlockedUntil = System.currentTimeMillis() + 5 * 60_000L
                firstNewPin = null
                _pinRequest.value = null
            } else {
                _pinRequest.value = PinRequest(PinMode.NEW, error = mismatchText)
            }
        }
    }

    fun cancelPin() {
        _pinRequest.value = null
        pinSuccess = null
        firstNewPin = null
    }

    /** Postavi / promeni PIN (ako PIN vec postoji, prvo se trazi stari). */
    fun setPin() = settingsGuard { _pinRequest.value = PinRequest(PinMode.NEW) }

    fun removePin() = settingsGuard { settingsRepository.updateDevice { it.copy(pinHash = null, lockedApps = emptySet()) } }

    fun toggleLockedApp(pkg: String) = settingsGuard {
        settingsRepository.updateDevice { d -> d.copy(lockedApps = if (pkg in d.lockedApps) d.lockedApps - pkg else d.lockedApps + pkg) }
    }

    /** Korak (rucno): iskljuci servise pristupacnosti drugih launchera, koji ih vracaju na ekran. */
    fun disableOtherLauncherServices(okText: String, msg: SetupStrings) = runSystem {
        snapshotPreviousHome()
        if (!adbWorks()) {
            openSettingsScreen(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
            throw IllegalStateException("${msg.adbOff} ${msg.otherManual}")
        }
        stopOtherServices()
        okText
    }

    private suspend fun stopOtherServices() {
        val homes = LauncherSystem.launchers(app).map { it.packageName }.toSet()
        val current = LauncherSystem.accessibilityServices(app)
        val kept = current.split(':').filter { it.isNotBlank() && it.substringBefore('/') !in homes }.joinToString(":")
        if (kept != current) {
            adb.shell("settings put secure enabled_accessibility_services '$kept'")
            if (kept.isEmpty()) adb.shell("settings put secure accessibility_enabled 0")
        }
        // A launcher holding WRITE_SECURE_SETTINGS (e.g. tvOS Launcher) re-enables its service at boot and takes
        // Home back; without the permission it can't.
        val revoked = (homes - app.packageName).filter { pkg ->
            app.packageManager.checkPermission(WRITE_SECURE, pkg) == PackageManager.PERMISSION_GRANTED &&
                runCatching { adb.shell("pm revoke $pkg $WRITE_SECURE") }.isSuccess
        }
        if (revoked.isNotEmpty()) settingsRepository.updateDevice { it.copy(revokedByUs = it.revokedByUs + revoked) }
    }

    // ---------- Azuriranje ----------

    private val _update = MutableStateFlow(com.maverick.launcher.data.UpdateState(currentName = com.maverick.launcher.data.Updater.currentVersion(app).second))
    val update: StateFlow<com.maverick.launcher.data.UpdateState> = _update.asStateFlow()
    private var lastUpdateCheck = 0L

    /** Proveri releases/latest.json (automatski najvise na 6 h, rucno uvek). */
    fun checkUpdate(manual: Boolean = false) {
        if (_update.value.checking || _update.value.progress != null) return
        if (!manual && System.currentTimeMillis() - lastUpdateCheck < 6 * 3600_000L) return
        _update.value = _update.value.copy(checking = true, error = null, upToDate = false)
        viewModelScope.launch {
            val lang = if (settings.value.language == com.maverick.launcher.data.Language.SR) "sr" else "en"
            runCatching { com.maverick.launcher.data.Updater.check("evolved", com.maverick.launcher.data.Updater.currentVersion(app).first, lang) }
                .onSuccess { info ->
                    lastUpdateCheck = System.currentTimeMillis()
                    _update.value = _update.value.copy(checking = false, available = info, upToDate = info == null)
                }
                .onFailure { e -> _update.value = _update.value.copy(checking = false, error = if (manual) e.message ?: e.javaClass.simpleName else null) }
        }
    }

    /** Preuzmi i instaliraj (preko lokalnog ADB-a tiho; inace sistemski instaler). Posle instalacije sistem ponovo pokrece launcher. */
    fun installUpdate() {
        val info = _update.value.available ?: return
        if (_update.value.progress != null) return
        _update.value = _update.value.copy(progress = 0, error = null)
        viewModelScope.launch {
            runCatching {
                val file = com.maverick.launcher.data.Updater.download(app, info) { p -> _update.value = _update.value.copy(progress = p) }
                com.maverick.launcher.data.Updater.install(app, file)
            }.onFailure { e ->
                com.maverick.launcher.data.DebugLog.log("update", "install failed", e)
                _update.value = _update.value.copy(progress = null, error = e.message ?: e.javaClass.simpleName)
            }
            // Sistemski instaler (bez ADB-a) pita korisnika; ako odbije, dugme ostaje.
            delay(4000)
            _update.value = _update.value.copy(progress = null)
        }
    }

    fun skipUpdate() {
        val code = _update.value.available?.versionCode ?: return
        settingsRepository.updateDevice { it.copy(skippedUpdate = code) }
    }

    // ---------- Zvuk ----------

    private val _audio = MutableStateFlow(com.maverick.launcher.data.AudioState())
    val audio: StateFlow<com.maverick.launcher.data.AudioState> = _audio.asStateFlow()

    fun refreshAudio() {
        viewModelScope.launch { _audio.value = com.maverick.launcher.data.AudioControl.scan(app) }
    }

    /** null = Maverick ne dira izlaz; "auto" ili kljuc uredjaja = postavi sada i pri svakom pokretanju. */
    fun setAudioOutput(choice: String?, okText: String) = runSystem {
        settingsRepository.updateDevice { it.copy(audioOutput = choice) }
        val target = choice?.let { com.maverick.launcher.data.AudioControl.apply(app, it, device.value.audioMixer) }
        delay(1500)
        _audio.value = com.maverick.launcher.data.AudioControl.scan(app)
        target?.let { "$okText: ${it.name}" } ?: okText
    }

    fun setAudioMixer(on: Boolean, okText: String) = runSystem {
        settingsRepository.updateDevice { it.copy(audioMixer = on) }
        device.value.audioOutput?.let { if (on) com.maverick.launcher.data.AudioControl.apply(app, it, true) }
        okText
    }

    fun changeVolume(delta: Int) {
        val v = com.maverick.launcher.data.AudioControl.setVolume(app, delta)
        _audio.value = _audio.value.copy(volume = v)
    }

    fun testSound() = com.maverick.launcher.data.AudioControl.testTone()

    /** Log na telefonu: mali HTTP server + QR (dijalog u LauncherApp prati DebugLog.viewer). */
    fun showLogOnPhone(msg: com.maverick.launcher.ui.i18n.DebugStrings) = viewModelScope.launch(Dispatchers.IO) {
        com.maverick.launcher.remote.RemoteServer.refresh()
        val host = com.maverick.launcher.remote.RemoteServer.state.value.host
        if (com.maverick.launcher.data.DebugLog.startViewer(host) == null) _systemAction.value = SystemActionState(message = msg.noNetwork, error = true)
    }

    fun saveLog(msg: com.maverick.launcher.ui.i18n.DebugStrings) = runSystem {
        kotlinx.coroutines.withContext(Dispatchers.IO) { com.maverick.launcher.data.DebugLog.saveToDownloads() }?.let { "${msg.saved} $it" } ?: throw IllegalStateException(msg.saveFailed)
    }

    fun clearLog(msg: com.maverick.launcher.ui.i18n.DebugStrings) = runSystem {
        kotlinx.coroutines.withContext(Dispatchers.IO) { com.maverick.launcher.data.DebugLog.clear() }
        msg.cleared
    }

    private companion object {
        fun feedKey(tab: MediaTab, service: StreamingService?) =
            if (service == null || tab == MediaTab.LIVE || tab == MediaTab.YOUTUBE) tab.name else "${tab.name}_${service.name}"

        const val WRITE_SECURE = "android.permission.WRITE_SECURE_SETTINGS"
    }
}

/** Oznaka kraja pretrage (poredi se po referenci). */
private val DONE: List<SearchResult> = ArrayList()
