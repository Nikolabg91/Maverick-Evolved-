@file:OptIn(kotlinx.coroutines.FlowPreview::class)

package com.maverick.launcher

import android.app.role.RoleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.debounce
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.maverick.launcher.data.AppInfo
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.HomeApp
import com.maverick.launcher.data.Provider
import com.maverick.launcher.data.Providers
import com.maverick.launcher.data.TvProviderSource
import com.maverick.launcher.data.YOUTUBE_SEARCH_ID
import com.maverick.launcher.data.MUSIC_SEARCH_PREFIX
import com.maverick.launcher.data.RadioPlayer
import com.maverick.launcher.data.isRadio
import com.maverick.launcher.ui.LauncherActions
import com.maverick.launcher.ui.LauncherApp
import com.maverick.launcher.ui.LauncherUiState
import com.maverick.launcher.ui.i18n.LocalStrings
import com.maverick.launcher.ui.i18n.Strings
import com.maverick.launcher.ui.theme.MaverickTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.onResume()
    }

    /** Tekstovi za odgovor na zahtev za ulogu HOME (jezik u trenutku pritiska). */
    private var homeRoleTexts: Pair<String, com.maverick.launcher.ui.i18n.SetupStrings>? = null
    private val homeRoleRequest = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        homeRoleTexts?.let { (ok, msg) -> viewModel.onHomeRoleResult(ok, msg) }
    }

    /**
     * Sistemski zahtev za ulogu HOME. Mora "for result": bez pozivaoca se prozor odmah sam zatvori
     * (zato ranije dugme nije radilo nista). true = prozor je otvoren.
     */
    private fun requestHomeRole(ok: String, msg: com.maverick.launcher.ui.i18n.SetupStrings): Boolean {
        homeRoleTexts = ok to msg
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                if (runCatching { homeRoleRequest.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME)) }.isSuccess) return true
            }
        }
        return runCatching { homeRoleRequest.launch(Intent(Settings.ACTION_HOME_SETTINGS)) }.isSuccess
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Launcher je pocetni ekran: Back zatvara dock / ide nivo gore, ali nikad ne izlazi.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = viewModel.onBack()
        })

        // Pretraga sa telefona: ako je launcher u pozadini, prvo Home (dovede ga napred), pa pretraga.
        lifecycleScope.launch {
            com.maverick.launcher.remote.RemoteServer.searches.collect { req ->
                if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) viewModel.remoteSearch(req)
                else {
                    if (pendingSearch == null) com.maverick.launcher.remote.RemoteServer.pressHome()
                    pendingSearch = req
                }
            }
        }
        // Ostale komande sa telefona (TV / Bioskop / Muzika, pusti rezultat pretrage).
        lifecycleScope.launch {
            com.maverick.launcher.remote.RemoteServer.actions.collect { a ->
                if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) runRemote(a)
                // Izbor linka ima smisla samo dok je prozor sa linkovima na ekranu.
                else if (a !is com.maverick.launcher.remote.RemoteAction.Link) {
                    if (pendingSearch == null && pendingAction == null) com.maverick.launcher.remote.RemoteServer.pressHome()
                    pendingAction = a
                }
            }
        }
        // Telefon prati jezik launchera i rezultate pretrage.
        lifecycleScope.launch {
            viewModel.settings.collect { com.maverick.launcher.remote.RemoteServer.setLanguage(if (it.language == com.maverick.launcher.data.Language.SR) "sr" else "en") }
        }
        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(viewModel.searchQuery, viewModel.searchResults, viewModel.searching, viewModel.searchKind) { q, r, busy, kind ->
                { com.maverick.launcher.remote.remoteResultsJson(q, r, busy, kind) { needsLink(it.item, it.source) } }
            }
                .debounce(150)
                .collect { json -> com.maverick.launcher.remote.RemoteServer.publishResults(json()) }
        }
        // Telefon prati sekciju i servis (filteri na daljinskom).
        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(viewModel.mediaTab, viewModel.service) { tab, service -> com.maverick.launcher.remote.remoteShelf(tab, service) }
                .debounce(60)
                .collect { com.maverick.launcher.remote.RemoteServer.publishShelf(it) }
        }
        // Prozor sa dodacima i linkovima se vidi i bira i na telefonu.
        lifecycleScope.launch {
            viewModel.streams.debounce(60).collect { com.maverick.launcher.remote.RemoteServer.publishStreams(com.maverick.launcher.remote.remoteStreamsJson(it)) }
        }

        setContent {
            val vm = viewModel
            val settings by vm.settings.collectAsStateWithLifecycle()
            val screen by vm.screen.collectAsStateWithLifecycle()
            val dockVisible by vm.dockVisible.collectAsStateWithLifecycle()
            val apps by vm.apps.collectAsStateWithLifecycle()
            val weather by vm.weather.collectAsStateWithLifecycle()
            val network by vm.network.collectAsStateWithLifecycle()
            val bluetooth by vm.bluetooth.collectAsStateWithLifecycle()
            val mediaTab by vm.mediaTab.collectAsStateWithLifecycle()
            val service by vm.service.collectAsStateWithLifecycle()
            val myList by vm.myList.collectAsStateWithLifecycle()
            val favoriteChannels by vm.favoriteChannels.collectAsStateWithLifecycle()
            val streamWindow by vm.streams.collectAsStateWithLifecycle()
            val stremioAddons by vm.stremioAddons.collectAsStateWithLifecycle()
            val tvProfiles by vm.tvProfiles.names.collectAsStateWithLifecycle()
            val mediaFeed by vm.mediaFeed.collectAsStateWithLifecycle()
            val musicFeed by vm.musicFeed.collectAsStateWithLifecycle()
            val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
            val searchResults by vm.searchResults.collectAsStateWithLifecycle()
            val sources by vm.sources.collectAsStateWithLifecycle()
            val iconPacks by vm.iconPacks.collectAsStateWithLifecycle()
            val system by vm.system.collectAsStateWithLifecycle()
            val battery by vm.battery.collectAsStateWithLifecycle()
            val profiles by vm.profiles.collectAsStateWithLifecycle()
            val activeProfileId by vm.activeProfileId.collectAsStateWithLifecycle()
            val device by vm.device.collectAsStateWithLifecycle()
            val pinRequest by vm.pinRequest.collectAsStateWithLifecycle()
            val iconPicker by vm.iconPicker.collectAsStateWithLifecycle()
            val appPicker by vm.appPicker.collectAsStateWithLifecycle()
            val musicSourcePicker by vm.musicSourcePicker.collectAsStateWithLifecycle()
            val searching by vm.searching.collectAsStateWithLifecycle()
            val searchKind by vm.searchKind.collectAsStateWithLifecycle()
            val videos by vm.videos.collectAsStateWithLifecycle()
            val details by vm.details.collectAsStateWithLifecycle()
            val searchGo by vm.searchGo.collectAsStateWithLifecycle()
            val musicJump by vm.musicJump.collectAsStateWithLifecycle()
            val systemAction by vm.systemAction.collectAsStateWithLifecycle()
            val audio by vm.audio.collectAsStateWithLifecycle()
            val update by vm.update.collectAsStateWithLifecycle()
            val debugLog by com.maverick.launcher.data.DebugLog.state.collectAsStateWithLifecycle()
            val strings = Strings.of(settings.language)

            val actions = remember(strings) {
                LauncherActions(
                    openScreen = vm::openScreen,
                    openDock = vm::openDock,
                    launchApp = ::launch,
                    openSystemSettings = { start(Intent(Settings.ACTION_SETTINGS)) },
                    selectMediaTab = vm::selectMediaTab,
                    selectService = vm::selectService,
                    toggleList = vm::toggleList,
                    closeStreams = vm::closeStreams,
                    pickSeason = vm::pickSeason,
                    pickEpisode = vm::pickEpisode,
                    pickAddon = vm::pickAddon,
                    playLink = ::playLink,
                    refreshStremio = vm::refreshStremio,
                    openInStremio = ::openInStremio,
                    readTvProfiles = ::readTvProfiles,
                    openContent = ::openContent,
                    search = vm::search,
                    pickSearchKind = vm::pickSearchKind,
                    loadDetails = vm::loadDetails,
                    updateSettings = vm::updateSettings,
                    chooseDefaultLauncher = { vm.makeDefault(strings.done, strings.setup) { requestHomeRole(strings.done, strings.setup) } },
                    setHomeService = { on -> vm.setHomeService(on, strings.done, strings.setup) },
                    openHomeApp = ::openHomeApp,
                    requestTvPermission = { permissionRequest.launch(arrayOf(TvProviderSource.PERMISSION)) },
                    closeDock = vm::closeDock,
                    appInfo = { pkg ->
                        vm.closeDock()
                        start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
                    },
                    moveDockApp = vm::moveDockApp,
                    removeFromDock = vm::removeFromDock,
                    openIconPicker = { pkg -> vm.openIconPicker(pkg, strings.iconOriginal, strings.iconBanner) },
                    setCustomIcon = vm::setCustomIcon,
                    closeIconPicker = vm::closeIconPicker,
                    addProfile = vm::addProfile,
                    renameProfile = vm::renameProfile,
                    switchProfile = vm::switchProfile,
                    deleteProfile = vm::deleteProfile,
                    submitPin = { code -> vm.submitPin(code, strings.pinWrong, strings.pinMismatch) },
                    cancelPin = vm::cancelPin,
                    setPin = vm::setPin,
                    removePin = vm::removePin,
                    toggleLockedApp = vm::toggleLockedApp,
                    disableOtherLauncherServices = { vm.disableOtherLauncherServices(strings.done, strings.setup) },
                    refreshAudio = vm::refreshAudio,
                    checkUpdate = { vm.checkUpdate(manual = true) },
                    installUpdate = vm::installUpdate,
                    skipUpdate = vm::skipUpdate,
                    dismissHomeSetup = vm::dismissHomeSetup,
                    setAudioOutput = { vm.setAudioOutput(it, strings.done) },
                    setAudioMixer = { vm.setAudioMixer(it, strings.done) },
                    changeVolume = vm::changeVolume,
                    testSound = vm::testSound,
                    setDebugLog = com.maverick.launcher.data.DebugLog::setEnabled,
                    showLogOnPhone = { vm.showLogOnPhone(strings.dbg) },
                    saveLog = { vm.saveLog(strings.dbg) },
                    clearLog = { vm.clearLog(strings.dbg) },
                    openMusic = { vm.openMusic(::launch) },
                    pickApp = vm::pickApp,
                    chooseApp = { kind, pkg -> vm.chooseApp(kind, pkg, ::launch) },
                    closeAppPicker = vm::closeAppPicker,
                    pickMusicSources = { vm.pickMusicSources() },
                    toggleMusicSource = vm::toggleMusicSource,
                    confirmMusicSources = { vm.confirmMusicSources(::launch) },
                    closeMusicSources = vm::closeMusicSources,
                    checkAdb = { vm.checkAdb(strings.adbOk, strings.setup) },
                    setStockLauncher = { enabled -> vm.setStockLauncher(enabled, strings.done, strings.setup) },
                    revertLauncher = { vm.revertLauncher(strings.done, ::openPreviousHome) },
                    optimize = ::optimizeNow,
                )
            }
            CompositionLocalProvider(LocalStrings provides strings) {
                MaverickTheme {
                    LauncherApp(
                        state = LauncherUiState(
                            screen = screen,
                            dockVisible = dockVisible,
                            settings = settings,
                            apps = apps,
                            weather = weather,
                            network = network,
                            bluetooth = bluetooth,
                            mediaTab = mediaTab,
                            service = service,
                            myList = myList,
                            favoriteChannels = favoriteChannels,
                            streamWindow = streamWindow,
                            stremioAddons = stremioAddons,
                            tvProfiles = tvProfiles.takeIf { vm.tvHasProfiles(vm.tvPackage()) },
                            mediaFeed = mediaFeed,
                            musicFeed = musicFeed,
                            searchQuery = searchQuery,
                            searchResults = searchResults,
                            sources = sources,
                            iconPacks = iconPacks,
                            system = system,
                            battery = battery,
                            profiles = profiles,
                            activeProfileId = activeProfileId,
                            device = device,
                            pinRequest = pinRequest,
                            iconPicker = iconPicker,
                            appPicker = appPicker,
                            musicSourcePicker = musicSourcePicker,
                            searching = searching,
                            searchKind = searchKind,
                            details = details,
                            videos = videos,
                            searchGo = searchGo,
                            musicJump = musicJump,
                            systemAction = systemAction,
                            audio = audio,
                            update = update,
                            debugLog = debugLog,
                        ),
                        actions = actions,
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            // Isti trik kao AOSP Launcher3: ako smo vec imali fokus i nismo "dovuceni napred",
            // korisnik je pritisnuo Home dok je launcher vec bio na ekranu.
            // Pouzdanije: ako je launcher bio zaustavljen (druga aplikacija preko njega), Home samo vraca
            // na pocetni ekran. Traka se otvara samo kad je launcher vec bio vidljiv i u fokusu.
            val broughtToFront = intent.flags and Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT != 0
            val sinceResume = android.os.SystemClock.uptimeMillis() - resumedAt
            val already = !stopped && hasWindowFocus() && !broughtToFront && sinceResume > 700
            com.maverick.launcher.data.DebugLog.log("home", "Home intent (launcher already on screen: $already)")
            viewModel.onHomePressed(alreadyOnHome = already)
        }
    }

    private var pendingSearch: com.maverick.launcher.remote.RemoteSearch? = null
    private var pendingAction: com.maverick.launcher.remote.RemoteAction? = null

    /** Optimizacija (dock / telefon): poruka na TV-u pre i posle. */
    private fun optimizeNow() {
        val strings = Strings.of(viewModel.settings.value.language)
        viewModel.closeDock()
        toast(strings.optimizing)
        lifecycleScope.launch {
            val r = viewModel.optimize()
            toast(if (r.usedAdb) strings.optimizeDone(r.stoppedApps, r.freedMb) else strings.optimizeNoAdb(r.freedMb))
        }
    }

    private fun runRemote(a: com.maverick.launcher.remote.RemoteAction) {
        when (a) {
            is com.maverick.launcher.remote.RemoteAction.Open -> when (a.section.substringBefore(' ')) {
                // TV aplikacija na profilu iz podesavanja; "live" = sekcija TV uzivo u launcheru.
                "tv" -> openTvFromRemote()
                "live" -> viewModel.remoteMediaTab(com.maverick.launcher.data.MediaTab.LIVE)
                "cinema" -> viewModel.remoteMediaTab(viewModel.mediaTab.value.takeIf { it != com.maverick.launcher.data.MediaTab.LIVE } ?: com.maverick.launcher.data.MediaTab.MOVIES)
                "music" -> { viewModel.closeDock(); viewModel.openMusic(::launch) }
                "movies" -> viewModel.remoteMediaTab(com.maverick.launcher.data.MediaTab.MOVIES, a.service)
                "series" -> viewModel.remoteMediaTab(com.maverick.launcher.data.MediaTab.SERIES, a.service)
                "tube" -> viewModel.remoteMediaTab(com.maverick.launcher.data.MediaTab.YOUTUBE)
                "recent", "playlists", "genres" -> viewModel.remoteMusicJump(a.section)
                "optimize" -> optimizeNow()
            }
            is com.maverick.launcher.remote.RemoteAction.Link -> viewModel.remoteLink(a)?.let(::playLink)
            is com.maverick.launcher.remote.RemoteAction.OpenResult -> {
                val r = viewModel.searchResults.value.firstOrNull { "${it.item.id}-${it.source.id}" == a.key } ?: return
                when {
                    r.item.isRadio() -> viewModel.playRadio(r.item)
                    r.item.type == com.maverick.launcher.data.ContentType.MUSIC -> {
                        openContent(r.item, r.source)
                        // Muzika svira u pozadini, launcher se vraca na ekran Muzika.
                        lifecycleScope.launch {
                            kotlinx.coroutines.delay(3500)
                            if (stopped) {
                                pendingAction = com.maverick.launcher.remote.RemoteAction.Open("music")
                                com.maverick.launcher.remote.RemoteServer.pressHome()
                            } else viewModel.openScreen(com.maverick.launcher.ui.Screen.MUSIC)
                        }
                    }
                    else -> openContent(r.item, r.source)
                }
            }
        }
    }

    /** true dok je launcher sakriven iza druge aplikacije (onStop -> onStart). */
    private var stopped = false
    private var closeStreamsWhenHidden = false
    private var resumedAt = 0L

    override fun onStart() {
        super.onStart()
        stopped = false
    }

    override fun onStop() {
        super.onStop()
        stopped = true
        viewModel.onHidden()
        // Film je krenuo: prozor sa linkovima ne ceka korisnika kad se vrati.
        if (closeStreamsWhenHidden) { closeStreamsWhenHidden = false; viewModel.closeStreams() }
    }

    override fun onResume() {
        super.onResume()
        resumedAt = android.os.SystemClock.uptimeMillis()
        // Korisnik se vratio: ne biraj vise profil i ne otvaraj kanal.
        tvJob?.cancel()
        com.maverick.launcher.service.Curtain.hide()
        viewModel.onResume()
        // Pretraga sa telefona koja je stigla dok je bila otvorena druga aplikacija.
        pendingSearch?.let { viewModel.remoteSearch(it); pendingSearch = null }
        pendingAction?.let { runRemote(it); pendingAction = null }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            // MENU na daljinskom otvara/zatvara dock.
            KeyEvent.KEYCODE_MENU -> {
                if (event.action == KeyEvent.ACTION_UP) viewModel.toggleDock()
                return true
            }
            // Play/Pause dok radio svira u launcheru.
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY, KeyEvent.KEYCODE_MEDIA_PAUSE -> if (RadioPlayer.playing.value != null) {
                if (event.action == KeyEvent.ACTION_UP) RadioPlayer.toggle()
                return true
            }
            KeyEvent.KEYCODE_MEDIA_STOP -> if (RadioPlayer.playing.value != null) {
                if (event.action == KeyEvent.ACTION_UP) RadioPlayer.stop()
                return true
            }
            // Esc (tastatura) radi kao Back: zatvara dock / ide nivo gore.
            KeyEvent.KEYCODE_ESCAPE -> {
                if (event.action == KeyEvent.ACTION_UP) onBackPressedDispatcher.onBackPressed()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun openTvFromRemote() {
        viewModel.closeStreams()
        val pkg = viewModel.tvPackage()
        val app = viewModel.apps.value.firstOrNull { it.packageName == pkg }
        if (app == null) { toast(texts.noTvApp); viewModel.pickTvApp() } else launch(app)
    }

    private fun launch(app: AppInfo) {
        viewModel.closeDock()
        viewModel.launchGuarded(app.packageName) {
            if (app.packageName == viewModel.tvPackage() && viewModel.tvHasProfiles(app.packageName)) openTvApp(app) else start(app.launchIntent)
        }
    }

    private var tvJob: kotlinx.coroutines.Job? = null

    /** TV aplikacija bez kanala: ako tek krece, iza zavese se udje u podeseni profil. */
    private fun openTvApp(app: AppInfo) {
        val want = viewModel.settings.value.tvProfile
        tvJob?.cancel()
        tvJob = lifecycleScope.launch {
            val curtain = com.maverick.launcher.service.Curtain
            if (want == null || !viewModel.tvProfiles.cold(app.packageName)) { start(app.launchIntent); return@launch }
            curtain.show(this@MainActivity, tvItem(app.label, app.packageName), texts.openingChannel, 3_000, hold = true)
            start(app.launchIntent)
            try { viewModel.tvProfiles.enter(app.packageName, want, cold = true, onAsk = { curtain.hide() }) } finally { curtain.hide() }
        }
    }

    private fun tvItem(title: String, pkg: String) = ContentItem(
        id = "tvapp", title = title, type = com.maverick.launcher.data.ContentType.VIDEO, year = null,
        origin = Providers.EON, source = Providers.EON, launchPackage = pkg,
    )

    /** Podesavanja: otvori TV aplikaciju iza zavese, procitaj imena profila sa ekrana za izbor i vrati se. */
    private fun readTvProfiles() {
        val pkg = viewModel.tvPackage() ?: return toast(texts.noTvApp)
        tvJob?.cancel()
        tvJob = lifecycleScope.launch {
            val curtain = com.maverick.launcher.service.Curtain
            val adb = com.maverick.launcher.data.LocalAdb.get(this@MainActivity)
            val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: packageManager.getLaunchIntentForPackage(pkg) ?: return@launch
            // Ekran za izbor se vidi samo pri hladnom startu. Bez ADB-a ne moze ni da se procita.
            if (adb.shellOrNull("am force-stop $pkg") == null) return@launch toast(texts.profilesFailed)
            curtain.show(this@MainActivity, tvItem(texts.tvProfile, pkg), texts.readingProfiles, 1_000, hold = true)
            start(intent)
            val found = viewModel.tvProfiles.learn(pkg)
            // Povratak gasi ovaj posao (onResume), pa poruka ide pre njega.
            if (found.isNullOrEmpty()) toast(texts.profilesFailed)
            adb.shellOrNull("am force-stop $pkg; am start -n $packageName/${MainActivity::class.java.name}")
            curtain.hide()
        }
    }

    /** Naslov u samom Stremiju (spisak dodataka nije dostupan). */
    private fun openInStremio() {
        val uri = viewModel.stremioDetails() ?: return
        val pkg = installedPackage(Providers.STREMIO) ?: return toast(texts.noStremio)
        viewModel.launchGuarded(pkg) {
            viewModel.closeStreams()
            if (!tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(pkg))) toast(texts.noStremio)
        }
    }

    /**
     * Pusta naslov: 1) deep link koji je dala aplikacija (Watch Next / kanal / Stremio),
     * 2) otvara aplikaciju izabranog izvora, 3) bilo koju aplikaciju na kojoj je dostupno.
     */
    private fun openContent(item: ContentItem, source: Provider?) {
        if (item.channelId != null) return openChannel(item)
        if (needsLink(item, source)) return viewModel.openStreams(item)
        val pkg = item.launchPackage ?: (source ?: item.source)?.packageNames?.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null || packageManager.getLeanbackLaunchIntentForPackage(it) != null }
        if (item.origin == Providers.YOUTUBE && item.id != YOUTUBE_SEARCH_ID) ytHistory.add(item)
        val music = item.type == com.maverick.launcher.data.ContentType.MUSIC && !item.isRadio() && !item.id.startsWith(MUSIC_SEARCH_PREFIX)
        viewModel.launchGuarded(pkg) { if (music) playMusic(item, source) else openBehindCurtain(item, source) }
    }

    /** Film ili serija iz kataloga / Stremija: prvo prozor sa dodacima. Naslov koji je druga aplikacija vec ponudila ide pravo u nju. */
    private fun needsLink(item: ContentItem, source: Provider?): Boolean {
        val title = item.type == com.maverick.launcher.data.ContentType.MOVIE || item.type == com.maverick.launcher.data.ContentType.SERIES
        val stremio = Providers.STREMIO.packageNames
        return title && item.imdbId != null && (item.launchPackage == null || item.launchPackage in stremio) &&
            (source == null || source.packageNames.any { it in stremio })
    }

    private val texts get() = Strings.of(viewModel.settings.value.language).evo

    /** Kanal uzivo: zavesa preko ekrana, TV aplikacija krece iza nje pravo na kanalu. */
    private fun openChannel(item: ContentItem) {
        val pkg = viewModel.tvPackage() ?: run { toast(texts.noTvApp); return viewModel.pickTvApp() }
        viewModel.launchGuarded(pkg) {
            RadioPlayer.stop()
            tvJob?.cancel()
            tvJob = lifecycleScope.launch {
                val curtain = com.maverick.launcher.service.Curtain
                val profiles = viewModel.tvHasProfiles(pkg)
                val cold = profiles && viewModel.tvProfiles.cold(pkg)
                curtain.show(this@MainActivity, item, texts.openingChannel, 20_000, hold = profiles)
                val intent = viewModel.live.channelIntent(item, pkg)
                val home = if (profiles && !cold) packageManager.getLeanbackLaunchIntentForPackage(pkg) else null
                if (intent != null && tryStart(home ?: intent)) {
                    viewModel.channelWatched(item)
                    if (home != null) {
                        viewModel.tvProfiles.switchChannel(pkg, viewModel.settings.value.tvProfile, onAsk = { curtain.hide() }) { tryStart(intent) }
                        curtain.hold = false
                    } else if (profiles) {
                        // Ako aplikacija krene od profila / menija, zaboravila je kanal: salje se ponovo.
                        viewModel.tvProfiles.enter(pkg, viewModel.settings.value.tvProfile, cold, onAsk = { curtain.hide() }) { tryStart(intent) }
                        curtain.hold = false
                    }
                    return@launch
                }
                // Kanal nije pronadjen: TV aplikacija se otvara normalno, bez zavese.
                com.maverick.launcher.service.Curtain.hide()
                toast(texts.channelNotFound)
                (packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: packageManager.getLaunchIntentForPackage(pkg))?.let { tryStart(it) }
            }
        }
    }

    /** Izabran link: Stremio plejer krece iza zavese tacno na tom linku. */
    private fun playLink(link: com.maverick.launcher.data.StreamLink) {
        val item = viewModel.streams.value?.item ?: return
        val (player, details) = viewModel.playerUris(link) ?: return
        val pkg = installedPackage(Providers.STREMIO) ?: return toast(texts.noStremio)
        viewModel.launchGuarded(pkg) {
            RadioPlayer.stop()
            lifecycleScope.launch {
                com.maverick.launcher.service.Curtain.show(this@MainActivity, item, texts.openingMovie, 45_000)
                closeStreamsWhenHidden = true
                val ok = listOf(player, details).any { tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(it)).setPackage(pkg)) }
                if (!ok) { closeStreamsWhenHidden = false; com.maverick.launcher.service.Curtain.hide(); toast(texts.noStremio) }
            }
        }
    }

    private fun installedPackage(p: Provider) =
        p.packageNames.firstOrNull { packageManager.getLaunchIntentForPackage(it) != null || packageManager.getLeanbackLaunchIntentForPackage(it) != null }

    /** Tube: snimak krece iza zavese. Ostale aplikacije (npr. izbor profila u Netflixu) se otvaraju bez nje. */
    private fun openBehindCurtain(item: ContentItem, source: Provider?) {
        if (item.origin != Providers.YOUTUBE || item.id == YOUTUBE_SEARCH_ID) return openContentNow(item, source)
        RadioPlayer.stop()
        lifecycleScope.launch {
            com.maverick.launcher.service.Curtain.show(this@MainActivity, item, texts.openingVideo, 12_000)
            openContentNow(item, source)
        }
    }

    private val ytHistory by lazy { com.maverick.launcher.data.YoutubeHistory(this) }

    /**
     * Muzika bez ulaska u aplikaciju: prvo u pozadini preko MediaSession-a aplikacije; ako ga ne dozvoli,
     * otvori stavku i vrati launcher (Muzika) cim zvuk krene.
     */
    private fun playMusic(item: ContentItem, source: Provider?) {
        RadioPlayer.stop()
        lifecycleScope.launch {
            if (com.maverick.launcher.data.BackgroundPlay.tryPlay(this@MainActivity, item)) {
                viewModel.openScreen(com.maverick.launcher.ui.Screen.MUSIC)
                return@launch
            }
            openContentNow(item, source)
            com.maverick.launcher.data.BackgroundPlay.waitForAudio(this@MainActivity)
            bringLauncherBack()
        }
    }

    /** Vrati launcher na ekran Muzika posle pokretanja muzike u drugoj aplikaciji. */
    private fun bringLauncherBack() {
        if (!stopped) { viewModel.openScreen(com.maverick.launcher.ui.Screen.MUSIC); return }
        viewModel.openScreen(com.maverick.launcher.ui.Screen.MUSIC)
        // Iz pozadine aktivnost ne moze sama da se pokrene: preko lokalnog ADB-a (kao HOME sa telefona),
        // a ako to ne uspe, obican startActivity (radi kad je Maverick podrazumevani launcher).
        lifecycleScope.launch {
            val ok = com.maverick.launcher.data.LocalAdb.get(this@MainActivity)
                .shellOrNull("am start -n $packageName/com.maverick.launcher.MainActivity --activity-no-animation") != null
            if (!ok) runCatching {
                startActivity(Intent(this@MainActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            }
        }
    }

    private fun openContentNow(item: ContentItem, source: Provider?) {
        if (item.isRadio()) {
            if (RadioPlayer.playing.value?.id == item.id) RadioPlayer.stop() else viewModel.playRadio(item)
            return
        }
        if (item.id.startsWith(MUSIC_SEARCH_PREFIX)) {
            // Aplikacija sama nadje i pusti upit (kao "pusti X na Spotify-u" preko Asistenta).
            RadioPlayer.stop()
            val play = Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .setPackage(item.launchPackage)
                .putExtra(android.app.SearchManager.QUERY, item.title)
                .putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            if (!tryStart(play)) item.source?.let { launchProviderIfInstalled(it) }
            return
        }
        if (item.type == com.maverick.launcher.data.ContentType.MUSIC) RadioPlayer.stop()
        // YouTube video, a korisnik je izabrao drugu aplikaciju za YouTube -> otvori isti video u njoj.
        val ytApp = viewModel.settings.value.youtubeApp
        if (ytApp != null && item.origin == Providers.YOUTUBE && item.launchPackage != ytApp) {
            val videoId = YT_ID.find(item.launchUri.orEmpty())?.groupValues?.get(1)
            val url = if (videoId != null) "https://www.youtube.com/watch?v=$videoId"
            else item.launchUri?.takeIf { it.startsWith("https://www.youtube.com/") }
            if (url != null && tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage(ytApp))) return
        }
        val target = source ?: item.source
        if (item.id == YOUTUBE_SEARCH_ID || target == null || target == item.source) {
            item.launchUri?.let { uri ->
                val intent = runCatching {
                    if (uri.startsWith("intent:")) Intent.parseUri(uri, Intent.URI_INTENT_SCHEME)
                    else Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                }.getOrNull()
                if (intent != null) {
                    item.launchPackage?.let { intent.setPackage(it) }
                    if (tryStart(intent)) return
                }
            }
        }
        for (provider in listOfNotNull(target) + item.availableOn + listOfNotNull(item.origin.takeIf { it != Providers.CINEMA })) {
            if (launchProviderIfInstalled(provider)) return
        }
        com.maverick.launcher.service.Curtain.hide()
        toast(notInstalled(target?.name ?: item.origin.name))
    }

    private fun launchProviderIfInstalled(provider: Provider): Boolean {
        for (pkg in provider.packageNames) {
            val intent = packageManager.getLeanbackLaunchIntentForPackage(pkg)
                ?: packageManager.getLaunchIntentForPackage(pkg)
                ?: continue
            if (tryStart(intent)) return true
        }
        return false
    }

    /** Izbor podrazumevanog launchera: Android 10+ preko RoleManager-a, inace sistemska podesavanja. */
    private fun chooseDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                if (tryStart(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))) return
            }
        }
        if (tryStart(Intent(Settings.ACTION_HOME_SETTINGS))) return
        start(Intent(Settings.ACTION_SETTINGS))
    }

    /** Posle vracanja: otvori prethodni launcher; ako se ne zna (ili nema ADB-a) -> sistemski izbor launchera. */
    private fun openPreviousHome(pkg: String?) = runOnUiThread {
        com.maverick.launcher.service.HomeButtonService.allowOthersUntil = System.currentTimeMillis() + 30_000L
        val target = pkg?.let { p ->
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage(p)
                .takeIf { packageManager.resolveActivity(it, 0) != null }
        }
        if (target != null && tryStart(target)) return@runOnUiThread
        if (!tryStart(Intent(Settings.ACTION_HOME_SETTINGS))) chooseDefaultLauncher()
    }

    private fun openHomeApp(home: HomeApp) {
        // Rucno izabran drugi launcher: Home servis ga ne preskace narednih 30 s.
        com.maverick.launcher.service.HomeButtonService.allowOthersUntil = System.currentTimeMillis() + 30_000L
        start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(home.component))
    }

    private fun start(intent: Intent) {
        if (!tryStart(intent)) toast(if (serbian) "Nije podržano na ovom uređaju" else "Not supported on this device")
    }

    private fun tryStart(intent: Intent): Boolean = try {
        startActivity(com.maverick.launcher.data.FlutterCompat.apply(this, intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: ActivityNotFoundException) {
        com.maverick.launcher.data.DebugLog.log("launch", "no activity for $intent")
        false
    } catch (e: SecurityException) {
        com.maverick.launcher.data.DebugLog.log("launch", "not allowed: $intent", e)
        false
    }

    private val serbian get() = viewModel.settings.value.language == com.maverick.launcher.data.Language.SR
    private fun notInstalled(app: String) = if (serbian) "$app nije instaliran na ovom uređaju" else "$app is not installed on this device"
    private fun toast(text: String) {
        com.maverick.launcher.data.DebugLog.log("toast", text)
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}

/** Id YouTube videa iz deep linka (watch?v=, youtu.be/, video_id=...). */
private val YT_ID = Regex("(?:[?&]v=|youtu\\.be/|/watch/|/embed/|video_?id=)([A-Za-z0-9_-]{11})")
