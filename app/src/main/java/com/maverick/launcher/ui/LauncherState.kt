package com.maverick.launcher.ui

import com.maverick.launcher.data.AppInfo
import com.maverick.launcher.data.BluetoothStatus
import com.maverick.launcher.data.BatteryStatus
import com.maverick.launcher.data.DeviceState
import com.maverick.launcher.data.Profile
import com.maverick.launcher.data.SettingsRepository
import com.maverick.launcher.data.ContentItem
import com.maverick.launcher.data.DockSettings
import com.maverick.launcher.data.HomeApp
import com.maverick.launcher.data.IconPack
import com.maverick.launcher.data.LauncherSettings
import com.maverick.launcher.data.MediaFeed
import com.maverick.launcher.data.MediaTab
import com.maverick.launcher.data.MusicFeed
import com.maverick.launcher.data.NetworkStatus
import com.maverick.launcher.data.Provider
import com.maverick.launcher.data.SearchResult
import com.maverick.launcher.data.SystemState
import com.maverick.launcher.data.Weather

enum class PinMode { UNLOCK, NEW, CONFIRM }

/** Otvoren dijalog za PIN. */
data class PinRequest(val mode: PinMode, val error: String? = null)

enum class AppPickerKind { TV, MUSIC, YOUTUBE }

/** Izbor aplikacije za TV / muziku; [launchAfter] = posle izbora odmah je otvori. */
data class AppPickerRequest(val kind: AppPickerKind, val launchAfter: Boolean)

/** Izbor aplikacija za muzicki feed: [candidates] prvo (muzicke), [selected] trenutno stiklirane. */
data class MusicSourcePicker(val candidates: List<String>, val selected: Set<String>, val openAfter: Boolean)

data class IconOption(val key: String?, val label: String, val bitmap: androidx.compose.ui.graphics.ImageBitmap)

/** Izbor ikonice za aplikaciju u traci. */
data class IconPicker(val packageName: String, val label: String, val options: List<IconOption>, val selected: String?)

/** Rezultat sistemske akcije (ADB): poruka ispod opcije u Podesavanja -> Opste. */
data class SystemActionState(val busy: Boolean = false, val message: String? = null, val error: Boolean = false)

/**
 * Prozor iz kog se bira link: dodaci (slider) -> linkovi izabranog dodatka.
 * [links] / [errors] su po adresi dodatka; dodatak kog nema ni u jednoj mapi jos se ucitava.
 */
data class StreamWindow(
    val item: ContentItem?,
    /** Spisak dodataka nije mogao da se procita iz Stremio aplikacije. */
    val unreadable: Boolean = false,
    val loadingAddons: Boolean = false,
    val addons: List<com.maverick.launcher.data.StreamAddon> = emptyList(),
    val addon: com.maverick.launcher.data.StreamAddon? = null,
    val links: Map<String, List<com.maverick.launcher.data.StreamLink>> = emptyMap(),
    val errors: Set<String> = emptySet(),
    val episodes: List<com.maverick.launcher.data.Episode> = emptyList(),
    val loadingEpisodes: Boolean = false,
    val season: Int = 1,
    val episode: com.maverick.launcher.data.Episode? = null,
) {
    /** Samo dodaci koji imaju linkove za ovaj naslov. */
    val shownAddons get() = addons.filter { !links[it.url].isNullOrEmpty() }
    /** Jos se ceka odgovor bar jednog dodatka. */
    val pending get() = addons.any { it.url !in links && it.url !in errors }
}

data class LauncherUiState(
    val screen: Screen = Screen.MEDIA,
    val dockVisible: Boolean = false,
    val settings: LauncherSettings = LauncherSettings(),
    val apps: List<AppInfo> = emptyList(),
    val weather: Weather? = null,
    val network: NetworkStatus = NetworkStatus.WIFI,
    val bluetooth: BluetoothStatus = BluetoothStatus.ON,
    val mediaTab: MediaTab = MediaTab.LIVE,
    /** Podmeni Filmova i Serija; null = "Sve". */
    val service: com.maverick.launcher.data.StreamingService? = null,
    val myList: List<ContentItem> = emptyList(),
    val favoriteChannels: Set<String> = emptySet(),
    val streamWindow: StreamWindow? = null,
    val stremioAddons: Int? = null,
    /** Profili TV aplikacije; null = ta aplikacija nema izbor profila. */
    val tvProfiles: List<String>? = null,
    val mediaFeed: MediaFeed = MediaFeed(),
    val musicFeed: MusicFeed = MusicFeed(),
    val searchQuery: String = "",
    val searchResults: List<SearchResult> = emptyList(),
    /** Aplikacije koje daju sadrzaj (Podesavanja -> Aplikacije). */
    val sources: List<Provider> = emptyList(),
    val iconPacks: List<IconPack> = emptyList(),
    val system: SystemState = SystemState(),
    /** Putanja ili URL trenutne pozadinske slike (null = podrazumevana). */
    val battery: BatteryStatus = BatteryStatus(),
    val profiles: List<Profile> = emptyList(),
    val activeProfileId: String = SettingsRepository.DEFAULT_ID,
    val device: DeviceState = DeviceState(),
    val pinRequest: PinRequest? = null,
    val iconPicker: IconPicker? = null,
    /** Samo za screenshot: otvoren QR prozor za daljinski. */
    val showRemoteQr: Boolean = false,
    val appPicker: AppPickerRequest? = null,
    val searching: Boolean = false,
    val searchKind: com.maverick.launcher.data.SearchKind = com.maverick.launcher.data.SearchKind.MOVIES,
    /** Glumci, rezija... po IMDb id-u (info panel). */
    /** YouTube snimci (id -> pregledi, datum, kanal, opis). */
    val videos: Map<String, com.maverick.launcher.data.YoutubeSource.Video> = emptyMap(),
    val details: Map<String, com.maverick.launcher.data.CinemetaSource.Meta> = emptyMap(),
    /** Povecava se kad telefon posalje ENTER: fokus prelazi na rezultate. */
    val searchGo: Int = 0,
    /** Telefon trazi fokus na sekciju Muzike ("recent" / "playlists" / "genres"); broj = svaki novi zahtev. */
    val musicJump: Pair<String, Int>? = null,
    val musicSourcePicker: MusicSourcePicker? = null,
    val systemAction: SystemActionState = SystemActionState(),
    val audio: com.maverick.launcher.data.AudioState = com.maverick.launcher.data.AudioState(),
    val update: com.maverick.launcher.data.UpdateState = com.maverick.launcher.data.UpdateState(),
    val debugLog: com.maverick.launcher.data.DebugLog.State = com.maverick.launcher.data.DebugLog.State(),
) {
    val dockSettings: DockSettings get() = settings.dock
    /** Aktivni profil; null kad nijedan profil nije definisan (tada se profil ne prikazuje u gornjoj traci). */
    val activeProfile: Profile? get() = profiles.find { it.id == activeProfileId }
}

class LauncherActions(
    val openScreen: (Screen) -> Unit = {},
    val openDock: () -> Unit = {},
    val launchApp: (AppInfo) -> Unit = {},
    val launchPackage: (Provider) -> Unit = {},
    val openSystemSettings: () -> Unit = {},
    val selectMediaTab: (MediaTab) -> Unit = {},
    val selectService: (com.maverick.launcher.data.StreamingService?) -> Unit = {},
    /** "+ Lista" za film/seriju, odnosno omiljeni kanal. */
    val toggleList: (ContentItem) -> Unit = {},
    val closeStreams: () -> Unit = {},
    val pickSeason: (Int) -> Unit = {},
    val pickEpisode: (com.maverick.launcher.data.Episode) -> Unit = {},
    val pickAddon: (com.maverick.launcher.data.StreamAddon) -> Unit = {},
    val playLink: (com.maverick.launcher.data.StreamLink) -> Unit = {},
    val refreshStremio: () -> Unit = {},
    /** Naslov iz prozora u samom Stremiju. */
    val openInStremio: () -> Unit = {},
    val readTvProfiles: () -> Unit = {},
    val openContent: (ContentItem, Provider?) -> Unit = { _, _ -> },
    val search: (String) -> Unit = {},
    val pickSearchKind: (com.maverick.launcher.data.SearchKind) -> Unit = {},
    val loadDetails: (ContentItem) -> Unit = {},
    val updateSettings: ((LauncherSettings) -> LauncherSettings) -> Unit = {},
    val chooseDefaultLauncher: () -> Unit = {},
    val setHomeService: (enabled: Boolean) -> Unit = {},
    val openHomeApp: (HomeApp) -> Unit = {},
    val requestTvPermission: () -> Unit = {},
    val requestImagePermission: () -> Unit = {},
    val closeDock: () -> Unit = {},
    val appInfo: (String) -> Unit = {},
    val moveDockApp: (String, Int) -> Unit = { _, _ -> },
    val removeFromDock: (String) -> Unit = {},
    val openIconPicker: (String) -> Unit = {},
    val setCustomIcon: (String, String?) -> Unit = { _, _ -> },
    val closeIconPicker: () -> Unit = {},
    val addProfile: (String, Int?) -> Unit = { _, _ -> },
    val editProfile: (String, String, Int?) -> Unit = { _, _, _ -> },
    val switchProfile: (String) -> Unit = {},
    val deleteProfile: (String) -> Unit = {},
    val submitPin: (String) -> Unit = {},
    val cancelPin: () -> Unit = {},
    val setPin: () -> Unit = {},
    val removePin: () -> Unit = {},
    val toggleLockedApp: (String) -> Unit = {},
    val disableOtherLauncherServices: () -> Unit = {},
    val refreshAudio: () -> Unit = {},
    val checkUpdate: () -> Unit = {},
    val installUpdate: () -> Unit = {},
    val skipUpdate: () -> Unit = {},
    /** Ponuda za pocetni ekran (prvo pokretanje): ne prikazuj vise. */
    val dismissHomeSetup: () -> Unit = {},
    val setAudioOutput: (String?) -> Unit = {},
    val setAudioMixer: (Boolean) -> Unit = {},
    val changeVolume: (Int) -> Unit = {},
    val testSound: () -> Unit = {},
    /** Dijagnostika: logovanje ukljuci/iskljuci, log na telefonu (QR), sacuvaj u Download, obrisi. */
    val setDebugLog: (Boolean) -> Unit = {},
    val showLogOnPhone: () -> Unit = {},
    val saveLog: () -> Unit = {},
    val clearLog: () -> Unit = {},
    val openTv: () -> Unit = {},
    val openMusic: () -> Unit = {},
    val pickApp: (AppPickerKind) -> Unit = {},
    val chooseApp: (AppPickerKind, String?) -> Unit = { _, _ -> },
    val closeAppPicker: () -> Unit = {},
    val pickMusicSources: () -> Unit = {},
    val toggleMusicSource: (String) -> Unit = {},
    val confirmMusicSources: () -> Unit = {},
    val closeMusicSources: () -> Unit = {},
    val checkAdb: () -> Unit = {},
    val setStockLauncher: (enabled: Boolean) -> Unit = {},
    val revertLauncher: () -> Unit = {},
    val optimize: () -> Unit = {},
) {
    fun updateDockSettings(transform: (DockSettings) -> DockSettings) = updateSettings { it.copy(dock = transform(it.dock)) }
}
